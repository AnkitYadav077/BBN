package D.A.P.ERP.config;

import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.GmailScopes;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.UserCredentials;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * Builds the Gmail client, and only when a server has asked for it.
 * <p>
 * The bean exists only while {@code erp.mail-order.enabled} is true, so the rest of the ERP runs
 * unchanged on a machine with no mail credentials. Everything that needs the client asks for it
 * through an {@code ObjectProvider} and says plainly that the pipeline is off when it is not
 * there.
 * <p>
 * The refresh token should have been granted for {@link GmailScopes#GMAIL_READONLY} and nothing
 * more. A token's scopes are fixed when it is granted, not when it is used, so this is a thing to
 * get right once, at the consent screen: nothing here sends, deletes or labels mail, and a
 * read-only token cannot be made to by a bug.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "erp.mail-order", name = "enabled", havingValue = "true")
public class GmailConfig {

    private final MailOrderProperties properties;

    @Bean
    public Gmail gmail() throws Exception {
        MailOrderProperties.Gmail settings = properties.gmail();
        require(settings.clientId(), "erp.mail-order.gmail.client-id");
        require(settings.clientSecret(), "erp.mail-order.gmail.client-secret");
        require(settings.refreshToken(), "erp.mail-order.gmail.refresh-token");
        require(settings.topicName(), "erp.mail-order.gmail.topic-name");
        require(settings.pushToken(), "erp.mail-order.gmail.push-token");

        // A refresh token, not a service account: this reads one ordinary mailbox, and a service
        // account would need domain-wide delegation - permission over every mailbox in the
        // organisation - to read one inbox.
        UserCredentials credentials = UserCredentials.newBuilder()
                .setClientId(settings.clientId())
                .setClientSecret(settings.clientSecret())
                .setRefreshToken(settings.refreshToken())
                .build();

        Gmail gmail = new Gmail.Builder(
                GoogleNetHttpTransport.newTrustedTransport(),
                GsonFactory.getDefaultInstance(),
                new HttpCredentialsAdapter(credentials))
                .setApplicationName("ERP")
                .build();

        log.info("Order mailbox is on: userId={}, topic={}", settings.userId(), settings.topicName());
        return gmail;
    }

    /**
     * Fails at startup rather than on the first mail, naming the setting that is missing.
     */
    private static void require(String value, String property) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalStateException(property
                    + " must be set when erp.mail-order.enabled is true");
        }
    }
}
