package D.A.P.ERP.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.List;

@Validated
@ConfigurationProperties(prefix = "erp.auth")
public record AuthProperties(
        @NotBlank String apiPrefix,
        @NotBlank String publicPrefix,
        @NotBlank String jwtSecret,
        @NotBlank String tokenEncryptionKey,
        @NotNull Duration tokenValidity,
        @NotNull Duration cacheExpiry,
        @Positive long maxCacheEntries,
        @NotEmpty List<String> allowedOrigins
) {
}
