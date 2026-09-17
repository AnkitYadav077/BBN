package D.A.P.ERP.service;

import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.UserMasterMapper;
import D.A.P.ERP.enums.Role;
import D.A.P.ERP.payload.request.PasswordUpdateRequest;
import D.A.P.ERP.payload.request.SuperAdminCreateRequest;
import D.A.P.ERP.payload.request.UserMasterCreateRequest;
import D.A.P.ERP.payload.request.UserMasterUpdateRequest;
import D.A.P.ERP.payload.response.UserMasterResponse;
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
    private final UserMasterMapper userMasterMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuthCacheProvider authCacheProvider;

    @Transactional
    public UserMasterResponse createSuperAdmin(SuperAdminCreateRequest request) {
        validateNewUser(request.email(), request.loginId(), request.phoneNo(),
                request.password(), request.confirmPassword());

        UserMaster superAdmin = userMasterMapper.toEntity(request);
        superAdmin.setPasswordHash(passwordEncoder.encode(request.password()));
        // null for the default super admin created at startup
        superAdmin.setCreatedByAdmin(getCurrentUser());

        UserMaster saved = userMasterRepository.save(superAdmin);
        log.info("Super admin created: uid={}, loginId={}", saved.getUid(), saved.getLoginId());

        return userMasterMapper.toResponse(saved);
    }

    @Transactional
    public UserMasterResponse create(UserMasterCreateRequest request) {
        UserMaster admin = getCurrentUser();
        if (admin == null) {
            throw new AuthenticationCredentialsNotFoundException("Login is required to create a user");
        }
        rejectSuperAdminRole(request.role());

        validateNewUser(request.email(), request.loginId(), request.phoneNo(),
                request.password(), request.confirmPassword());

        UserMaster user = userMasterMapper.toEntity(request);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setCreatedByAdmin(admin);

        UserMaster saved = userMasterRepository.save(user);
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
        List<String> changedFields = ChangeTracker.changedFields(request, user);
        if (request.role() != null && request.role() != user.getRole()) {
            validateRoleChange(user, request.role());
        }

        if (request.email() != null && !request.email().equals(user.getEmail())) {
            validateUniqueEmail(request.email());
        }
        if (request.phoneNo() != null && !request.phoneNo().equals(user.getPhoneNo())) {
            validateUniquePhoneNo(request.phoneNo());
        }

        userMasterMapper.updateEntity(request, user);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        UserMaster updated = userMasterRepository.saveAndFlush(user);
        // logged-in sessions of this user must pick up the new role/details
        authCacheProvider.evict(updated.getLoginId());
        log.info("User updated: uid={}, loginId={}, changedFields={}", uid, updated.getLoginId(), changedFields);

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

        if (!ownPassword && target.getRole() == Role.SUPER_ADMIN && actor.getRole() != Role.SUPER_ADMIN) {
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
        userMasterRepository.saveAndFlush(target);
        authCacheProvider.evict(target.getLoginId());

        log.info("Password updated: uid={}, loginId={}, ownPassword={}", uid, target.getLoginId(), ownPassword);
    }

    @Transactional
    public void deleteByUid(String uid) {
        UserMaster user = findByUid(uid);
        if (userMasterRepository.existsByCreatedByAdmin(user)) {
            throw new BadRequestException("Cannot delete user with uid " + uid + " because it has created users");
        }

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
    private void validateRoleChange(UserMaster target, Role newRole) {
        UserMaster actor = getCurrentUser();
        if (actor == null) {
            throw new AuthenticationCredentialsNotFoundException("Login is required to change a role");
        }
        if (actor.getId().equals(target.getId())) {
            log.warn("Role change denied: {} tried to change own role to {}", actor.getLoginId(), newRole);
            throw new BadRequestException("You cannot change your own role");
        }
        if (target.getRole() == Role.SUPER_ADMIN && actor.getRole() != Role.SUPER_ADMIN) {
            log.warn("Role change denied: {} tried to change super admin role uid={}", actor.getLoginId(), target.getUid());
            throw new AccessDeniedException("Only a super admin can change a super admin's role");
        }
        rejectSuperAdminRole(newRole);
    }

    private void rejectSuperAdminRole(Role role) {
        if (role == Role.SUPER_ADMIN) {
            throw new BadRequestException("SUPER_ADMIN role can only be given with /api/v1/superadmin");
        }
    }

    private void validateNewUser(String email, String loginId, String phoneNo,
                                 String password, String confirmPassword) {
        validatePasswordMatch(password, confirmPassword);
        validateUniqueEmail(email);
        validateUniqueLoginId(loginId);
        validateUniquePhoneNo(phoneNo);
    }

    private void validatePasswordMatch(String password, String confirmPassword) {
        if (!Objects.equals(password, confirmPassword)) {
            throw new BadRequestException("Password and confirm password do not match");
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
