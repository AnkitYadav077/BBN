package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.RoleMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.RoleMasterMapper;
import D.A.P.ERP.payload.request.RoleMasterRequest;
import D.A.P.ERP.payload.response.RoleMasterResponse;
import D.A.P.ERP.repo.RoleMasterRepository;
import D.A.P.ERP.repo.UserMasterRepository;
import D.A.P.ERP.security.AuthCacheProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RoleMasterService extends BaseService {

    private static final String RESOURCE = "Role";
    private static final Set<String> SYSTEM_ROLES = Set.of(RoleMaster.SUPER_ADMIN, RoleMaster.ADMIN);

    private final RoleMasterRepository roleMasterRepository;
    private final UserMasterRepository userMasterRepository;
    private final RoleMasterMapper roleMasterMapper;
    private final AuthCacheProvider authCacheProvider;
    private final AuditService auditService;

    /**
     * Creates the default SUPER_ADMIN and ADMIN roles at startup if they do not exist yet.
     */
    @Transactional
    public void createDefaultRolesIfMissing() {
        for (String roleName : List.of(RoleMaster.SUPER_ADMIN, RoleMaster.ADMIN)) {
            if (roleMasterRepository.existsByRoleName(roleName)) {
                continue;
            }
            RoleMaster role = new RoleMaster();
            role.setRoleName(roleName);
            RoleMaster saved = roleMasterRepository.save(role);
            log.info("Default role created: uid={}, roleName={}", saved.getUid(), saved.getRoleName());
        }
    }

    @Transactional
    public RoleMasterResponse create(RoleMasterRequest request) {
        String roleName = normalizeRoleName(request.roleName());
        validateUniqueRoleName(roleName);

        RoleMaster role = new RoleMaster();
        role.setRoleName(roleName);

        RoleMaster saved = roleMasterRepository.save(role);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getRoleName());
        log.info("Role created: uid={}, roleName={}", saved.getUid(), saved.getRoleName());

        return roleMasterMapper.toResponse(saved);
    }

    public List<RoleMasterResponse> getAll() {
        List<RoleMaster> roles = roleMasterRepository.findAll();
        log.info("All roles fetched: count={}", roles.size());

        return roleMasterMapper.toResponseList(roles);
    }

    @Transactional
    public RoleMasterResponse updateByUid(String uid, RoleMasterRequest request) {
        RoleMaster role = findByUid(uid);
        rejectSystemRole(role, "updated");

        String oldName = role.getRoleName();
        String newName = normalizeRoleName(request.roleName());
        if (newName.equals(oldName)) {
            return roleMasterMapper.toResponse(role);
        }
        validateUniqueRoleName(newName);

        role.setRoleName(newName);
        auditService.recordUpdate(RESOURCE, uid, newName, List.of(new AuditChange("roleName", oldName, newName)));

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        RoleMaster updated = roleMasterRepository.saveAndFlush(role);
        // logged-in users with this role must pick up the new name for permission checks
        authCacheProvider.evictAll();
        log.info("Role updated: uid={}, roleName {} -> {}", uid, oldName, newName);

        return roleMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        RoleMaster role = findByUid(uid);
        rejectSystemRole(role, "deleted");
        if (userMasterRepository.existsByRole(role)) {
            throw new BadRequestException("Cannot delete role " + role.getRoleName() + " because users have this role");
        }

        auditService.recordDelete(RESOURCE, uid, role.getRoleName());
        roleMasterRepository.delete(role);
        log.info("Role deleted: uid={}, roleName={}", uid, role.getRoleName());
    }

    private RoleMaster findByUid(String uid) {
        return roleMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private void rejectSystemRole(RoleMaster role, String action) {
        if (SYSTEM_ROLES.contains(role.getRoleName())) {
            throw new BadRequestException(role.getRoleName() + " role cannot be " + action);
        }
    }

    private void validateUniqueRoleName(String roleName) {
        if (roleMasterRepository.existsByRoleName(roleName)) {
            throw new DuplicateResourceException(RESOURCE, "roleName", roleName);
        }
    }

    // "  store manager " -> STORE_MANAGER
    private static String normalizeRoleName(String roleName) {
        return roleName.trim().replaceAll("[\\s_]+", "_").toUpperCase(Locale.ROOT);
    }
}
