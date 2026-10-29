package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.DepartmentMaster;
import D.A.P.ERP.entity.RoleMaster;
import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.UserMasterMapper;
import D.A.P.ERP.payload.request.LoginIdUpdateRequest;
import D.A.P.ERP.payload.request.PasswordUpdateRequest;
import D.A.P.ERP.payload.request.SuperAdminCreateRequest;
import D.A.P.ERP.payload.request.UserMasterCreateRequest;
import D.A.P.ERP.payload.request.UserMasterUpdateRequest;
import D.A.P.ERP.payload.response.UserMasterResponse;
import D.A.P.ERP.repo.DepartmentMasterRepository;
import D.A.P.ERP.repo.RoleMasterRepository;
import D.A.P.ERP.repo.UserMasterRepository;
import D.A.P.ERP.security.AuthCacheProvider;
import D.A.P.ERP.utils.ChangeTracker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserMasterService extends BaseService {

    private static final String RESOURCE = "User";

    private final UserMasterRepository userMasterRepository;
    private final RoleMasterRepository roleMasterRepository;
    private final DepartmentMasterRepository departmentMasterRepository;
    private final UserMasterMapper userMasterMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuthCacheProvider authCacheProvider;
    private final AuditService auditService;

    @Transactional
    public UserMasterResponse createSuperAdmin(SuperAdminCreateRequest request) {
        validateNewUser(request.username(), request.email(), request.loginId(), request.phoneNo(),
                request.password(), request.confirmPassword());

        UserMaster superAdmin = userMasterMapper.toEntity(request);
        superAdmin.setRole(roleMasterRepository.findByRoleName(RoleMaster.SUPER_ADMIN)
                .orElseThrow(() -> new IllegalStateException("Default SUPER_ADMIN role is missing")));
        superAdmin.setDepartment(findDepartmentByUidOrNull(request.departmentUid()));
        // BaseEntity fills createdBy with the logged-in user; null for the default super admin at startup
        superAdmin.setPasswordHash(passwordEncoder.encode(request.password()));

        UserMaster saved = userMasterRepository.save(superAdmin);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getUsername());
        log.info("Super admin created: uid={}, loginId={}", saved.getUid(), saved.getLoginId());

        return userMasterMapper.toResponse(saved);
    }

    @Transactional
    public UserMasterResponse create(UserMasterCreateRequest request) {
        UserMaster admin = getCurrentUser();
        if (admin == null) {
            throw new AuthenticationCredentialsNotFoundException("Login is required to create a user");
        }
        RoleMaster role = findRoleByUid(request.roleUid());
        rejectSuperAdminRole(role);

        validateNewUser(request.username(), request.email(), request.loginId(), request.phoneNo(),
                request.password(), request.confirmPassword());

        UserMaster user = userMasterMapper.toEntity(request);
        user.setRole(role);
        user.setDepartment(findDepartmentByUidOrNull(request.departmentUid()));
        user.setPasswordHash(passwordEncoder.encode(request.password()));

        UserMaster saved = userMasterRepository.save(user);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getUsername());
        log.info("User created: uid={}, loginId={}, adminUid={}", saved.getUid(), saved.getLoginId(), admin.getUid());

        return userMasterMapper.toResponse(saved);
    }

    public UserMasterResponse getByUid(String uid) {
        UserMaster user = findByUid(uid);
        log.info("User fetched: uid={}", uid);

        return userMasterMapper.toResponse(user);
    }

    public List<UserMasterResponse> getAll() {
        List<UserMaster> users = userMasterRepository.findAll();
        log.info("All users fetched: count={}", users.size());

        return userMasterMapper.toResponseList(users);
    }

    @Transactional
    public UserMasterResponse updateByUid(String uid, UserMasterUpdateRequest request) {
        UserMaster user = findByUid(uid);
        List<AuditChange> changes = ChangeTracker.changes(request, user);
        if (request.roleUid() != null && !request.roleUid().equals(user.getRole().getUid())) {
            RoleMaster newRole = findRoleByUid(request.roleUid());
            validateRoleChange(user, newRole);
            changes.add(new AuditChange("role", user.getRole().getRoleName(), newRole.getRoleName()));
            user.setRole(newRole);
        }

        String currentDepartmentUid = user.getDepartment() != null ? user.getDepartment().getUid() : null;
        if (request.departmentUid() != null && !request.departmentUid().equals(currentDepartmentUid)) {
            DepartmentMaster newDepartment = findDepartmentByUid(request.departmentUid());
            String oldDepartmentName = user.getDepartment() != null ? user.getDepartment().getDepartmentName() : null;
            changes.add(new AuditChange("department", oldDepartmentName, newDepartment.getDepartmentName()));
            user.setDepartment(newDepartment);
        }

        // a rename that only changes case still belongs to this user, so it is no duplicate
        if (request.username() != null && !request.username().equalsIgnoreCase(user.getUsername())) {
            validateUniqueUsername(request.username());
        }
        if (request.email() != null && !request.email().equals(user.getEmail())) {
            validateUniqueEmail(request.email());
        }
        if (request.phoneNo() != null && !request.phoneNo().equals(user.getPhoneNo())) {
            validateUniquePhoneNo(request.phoneNo());
        }

        userMasterMapper.updateEntity(request, user);
        auditService.recordUpdate(RESOURCE, uid, user.getUsername(), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        UserMaster updated = userMasterRepository.saveAndFlush(user);
        // logged-in sessions of this user must pick up the new role/details
        authCacheProvider.evict(updated.getLoginId());
        log.info("User updated: uid={}, loginId={}, changedFields={}", uid, updated.getLoginId(),
                ChangeTracker.fieldNames(changes));

        return userMasterMapper.toResponse(updated);
    }

    /**
     * SUPER_ADMIN and ADMIN can change their own password (current password required) and other users' passwords.
     * An ADMIN cannot change a SUPER_ADMIN's password. All existing tokens of the user stop working.
     */
    @Transactional
    public void updatePassword(String uid, PasswordUpdateRequest request) {
        UserMaster actor = getCurrentUser();
        if (actor == null) {
            throw new AuthenticationCredentialsNotFoundException("Login is required to update a password");
        }

        UserMaster target = findByUid(uid);
        boolean ownPassword = actor.getId().equals(target.getId());

        if (!ownPassword && isSuperAdmin(target) && !isSuperAdmin(actor)) {
            log.warn("Password update denied: {} tried to change super admin password uid={}", actor.getLoginId(), uid);
            throw new AccessDeniedException("Only a super admin can change a super admin's password");
        }
        if (ownPassword && (request.currentPassword() == null
                || !passwordEncoder.matches(request.currentPassword(), target.getPasswordHash()))) {
            throw new BadRequestException("Current password is incorrect");
        }
        validatePasswordMatch(request.newPassword(), request.confirmPassword());
        if (passwordEncoder.matches(request.newPassword(), target.getPasswordHash())) {
            throw new BadRequestException("New password must be different from the current password");
        }

        target.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        target.setPasswordChangedAt(Instant.now());
        auditService.recordUpdate(RESOURCE, uid, target.getUsername(), List.of(
                new AuditChange("password", AuditService.HIDDEN_VALUE, AuditService.HIDDEN_VALUE)));

        userMasterRepository.saveAndFlush(target);
        authCacheProvider.evict(target.getLoginId());

        log.info("Password updated: uid={}, loginId={}, ownPassword={}", uid, target.getLoginId(), ownPassword);
    }

    /**
     * SUPER_ADMIN and ADMIN can change their own login id (current password required) and other users' login ids.
     * An ADMIN cannot change a SUPER_ADMIN's login id. All existing tokens of the user stop working.
     */
    @Transactional
    public void updateLoginId(String uid, LoginIdUpdateRequest request) {
        UserMaster actor = getCurrentUser();
        if (actor == null) {
            throw new AuthenticationCredentialsNotFoundException("Login is required to update a login id");
        }

        UserMaster target = findByUid(uid);
        boolean ownLoginId = actor.getId().equals(target.getId());

        if (!ownLoginId && isSuperAdmin(target) && !isSuperAdmin(actor)) {
            log.warn("Login id update denied: {} tried to change super admin login id uid={}", actor.getLoginId(), uid);
            throw new AccessDeniedException("Only a super admin can change a super admin's login id");
        }
        if (ownLoginId && (request.currentPassword() == null
                || !passwordEncoder.matches(request.currentPassword(), target.getPasswordHash()))) {
            throw new BadRequestException("Current password is incorrect");
        }
        if (request.newLoginId().equals(target.getLoginId())) {
            throw new BadRequestException("New login id must be different from the current login id");
        }
        validateUniqueLoginId(request.newLoginId());

        String oldLoginId = target.getLoginId();
        target.setLoginId(request.newLoginId());
        auditService.recordUpdate(RESOURCE, uid, target.getUsername(),
                List.of(new AuditChange("loginId", oldLoginId, target.getLoginId())));

        userMasterRepository.saveAndFlush(target);
        // evict both ids: the old one so tokens holding it are not served from the cache
        authCacheProvider.evict(oldLoginId);
        authCacheProvider.evict(target.getLoginId());

        log.info("Login id updated: uid={}, oldLoginId={}, newLoginId={}, ownLoginId={}",
                uid, oldLoginId, target.getLoginId(), ownLoginId);
    }

    @Transactional
    public void deleteByUid(String uid) {
        UserMaster user = findByUid(uid);
        if (userMasterRepository.existsByCreatedBy(user)) {
            throw new BadRequestException("Cannot delete user with uid " + uid + " because it has created users");
        }

        if (departmentMasterRepository.existsByHead(user)) {
            throw new BadRequestException("Cannot delete user " + user.getUsername()
                    + " because they are the head of a department");
        }

        auditService.recordDelete(RESOURCE, uid, user.getUsername());
        userMasterRepository.delete(user);
        authCacheProvider.evict(user.getLoginId());
        log.info("User deleted: uid={}, loginId={}", uid, user.getLoginId());
    }

    private UserMaster findByUid(String uid) {
        return userMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    /**
     * Nobody can change their own role. An ADMIN cannot change a SUPER_ADMIN's role.
     * Sending the user's current role is not a change and is allowed.
     */
    private void validateRoleChange(UserMaster target, RoleMaster newRole) {
        UserMaster actor = getCurrentUser();
        if (actor == null) {
            throw new AuthenticationCredentialsNotFoundException("Login is required to change a role");
        }
        if (actor.getId().equals(target.getId())) {
            log.warn("Role change denied: {} tried to change own role to {}", actor.getLoginId(), newRole.getRoleName());
            throw new BadRequestException("You cannot change your own role");
        }
        if (isSuperAdmin(target) && !isSuperAdmin(actor)) {
            log.warn("Role change denied: {} tried to change super admin role uid={}", actor.getLoginId(), target.getUid());
            throw new AccessDeniedException("Only a super admin can change a super admin's role");
        }
        rejectSuperAdminRole(newRole);
    }

    private RoleMaster findRoleByUid(String roleUid) {
        return roleMasterRepository.findByUid(roleUid)
                .orElseThrow(() -> new ResourceNotFoundException("Role", "uid", roleUid));
    }

    // department is optional on a user, so no uid means no department
    private DepartmentMaster findDepartmentByUidOrNull(String departmentUid) {
        return departmentUid == null ? null : findDepartmentByUid(departmentUid);
    }

    private DepartmentMaster findDepartmentByUid(String departmentUid) {
        return departmentMasterRepository.findByUid(departmentUid)
                .orElseThrow(() -> new ResourceNotFoundException("Department", "uid", departmentUid));
    }

    private static boolean isSuperAdmin(UserMaster user) {
        return RoleMaster.SUPER_ADMIN.equals(user.getRole().getRoleName());
    }

    private void rejectSuperAdminRole(RoleMaster role) {
        if (RoleMaster.SUPER_ADMIN.equals(role.getRoleName())) {
            throw new BadRequestException("SUPER_ADMIN role can only be given with /api/v1/superadmin");
        }
    }

    private void validateNewUser(String username, String email, String loginId, String phoneNo,
                                 String password, String confirmPassword) {
        validatePasswordMatch(password, confirmPassword);
        validateUniqueUsername(username);
        validateUniqueEmail(email);
        validateUniqueLoginId(loginId);
        validateUniquePhoneNo(phoneNo);
    }

    private void validatePasswordMatch(String password, String confirmPassword) {
        if (!Objects.equals(password, confirmPassword)) {
            throw new BadRequestException("Password and confirm password do not match");
        }
    }

    private void validateUniqueUsername(String username) {
        if (userMasterRepository.existsByUsernameIgnoreCase(username)) {
            throw new DuplicateResourceException(RESOURCE, "username", username);
        }
    }

    private void validateUniqueEmail(String email) {
        if (userMasterRepository.existsByEmail(email)) {
            throw new DuplicateResourceException(RESOURCE, "email", email);
        }
    }

    private void validateUniqueLoginId(String loginId) {
        if (userMasterRepository.existsByLoginId(loginId)) {
            throw new DuplicateResourceException(RESOURCE, "loginId", loginId);
        }
    }

    private void validateUniquePhoneNo(String phoneNo) {
        if (phoneNo != null && userMasterRepository.existsByPhoneNo(phoneNo)) {
            throw new DuplicateResourceException(RESOURCE, "phoneNo", phoneNo);
        }
    }
}
