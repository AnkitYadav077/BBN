package D.A.P.ERP.config;

import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import java.time.Duration;

/**
 * The client that reads orders, built only when a server has switched the pipeline on.
 * <p>
 * The timeout is generous on purpose. A twelve-page order in a scanned-but-text PDF is a large
 * document, and the model is being asked to be careful with it; cutting it off at the default
 * thirty seconds would turn slow work into failed work.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "erp.mail-order", name = "enabled", havingValue = "true")
public class OpenAiConfig {

    private final MailOrderProperties properties;

    @Bean
    public OpenAIClient openAiClient() {
        String apiKey = properties.ai().apiKey();
        if (!StringUtils.hasText(apiKey)) {
            throw new IllegalStateException("erp.mail-order.ai.api-key must be set when "
                    + "erp.mail-order.enabled is true");
        }
        log.info("Orders will be read by {}", properties.ai().model());

        return OpenAIOkHttpClient.builder()
                .apiKey(apiKey)
                .timeout(Duration.ofMinutes(5))
                // a failed call here is a mail left unread, so the obvious retries are worth
                // having; the SDK only retries what is safe to retry
                .maxRetries(3)
                .build();
    }
}
