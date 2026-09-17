package D.A.P.ERP.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "erp.bootstrap.super-admin")
public record SuperAdminBootstrapProperties(
        boolean enabled,
        String username,
        String email,
        String loginId,
        String password
) {
}
