package D.A.P.ERP.config;

import D.A.P.ERP.entity.RoleMaster;
import D.A.P.ERP.payload.request.SuperAdminCreateRequest;
import D.A.P.ERP.repo.UserMasterRepository;
import D.A.P.ERP.service.RoleMasterService;
import D.A.P.ERP.service.UserMasterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * At startup creates the SUPER_ADMIN and ADMIN roles when missing, and the first super admin when none exists,
 * so someone can log in and create other roles and users.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SuperAdminBootstrap implements ApplicationRunner {

    private final SuperAdminBootstrapProperties properties;
    private final UserMasterRepository userMasterRepository;
    private final RoleMasterService roleMasterService;
    private final UserMasterService userMasterService;

    @Override
    public void run(ApplicationArguments args) {
        // always needed: permission checks use these role names
        roleMasterService.createDefaultRolesIfMissing();

        if (!properties.enabled()) {
            log.info("Default super admin creation is disabled");
            return;
        }
        if (userMasterRepository.existsByRole_RoleName(RoleMaster.SUPER_ADMIN)) {
            log.info("Super admin already exists, default super admin not created");
            return;
        }

        userMasterService.createSuperAdmin(new SuperAdminCreateRequest(
                properties.username(),
                properties.email(),
                null,
                null,
                null,
                properties.loginId(),
                properties.password(),
                properties.password()));

        log.warn("Default super admin created with loginId={}. Change its password before going live.", properties.loginId());
    }
}
