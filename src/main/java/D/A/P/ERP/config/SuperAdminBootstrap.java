package D.A.P.ERP.config;

import D.A.P.ERP.enums.Role;
import D.A.P.ERP.payload.request.SuperAdminCreateRequest;
import D.A.P.ERP.repo.UserMasterRepository;
import D.A.P.ERP.service.UserMasterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Creates the first super admin at startup when none exists, so someone can log in and create other users.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SuperAdminBootstrap implements ApplicationRunner {

    private final SuperAdminBootstrapProperties properties;
    private final UserMasterRepository userMasterRepository;
    private final UserMasterService userMasterService;

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.enabled()) {
            log.info("Default super admin creation is disabled");
            return;
        }
        if (userMasterRepository.existsByRole(Role.SUPER_ADMIN)) {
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
