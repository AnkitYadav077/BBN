package D.A.P.ERP.config;

import D.A.P.ERP.service.storage.ImageStore;
import D.A.P.ERP.service.storage.LocalImageStore;
import D.A.P.ERP.service.storage.S3ImageStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.apache.ApacheHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;

import java.net.URI;

/**
 * Builds the stores the app keeps files in, picked by {@code erp.storage.type}: folders on disk
 * for local work, an S3 bucket in production.
 * <p>
 * There are two, side by side rather than one inside the other: SKU images under their folder,
 * order documents under theirs. One bucket, one set of credentials, one backup - but the two
 * kinds of file are unrelated and neither belongs underneath the other.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class StorageConfig {

    public static final String MAIL_ATTACHMENT_STORE = "mailAttachmentStore";

    private final StorageProperties storageProperties;
    private final MailOrderProperties mailOrderProperties;

    /**
     * Where SKU images go. Primary because it is the one almost everything means by "the store".
     */
    @Bean
    @Primary
    public ImageStore imageStore() {
        ImageStore store = storeAt(storageProperties.skuImageDir());
        log.info("SKU images will be stored in {} as WebP at quality {}", store.describe(),
                storageProperties.webpQuality());

        return store;
    }

    /**
     * Where the PDFs, spreadsheets and Word files that arrive with order mails go.
     */
    @Bean(MAIL_ATTACHMENT_STORE)
    public ImageStore mailAttachmentStore() {
        ImageStore store = storeAt(mailOrderProperties.attachmentDir());
        log.info("Order documents will be stored in {}", store.describe());

        return store;
    }

    private ImageStore storeAt(String folderOrPrefix) {
        return storageProperties.type() == StorageProperties.Type.S3
                ? new S3ImageStore(s3Client(), storageProperties.s3().bucket(), folderOrPrefix)
                : new LocalImageStore(folderOrPrefix);
    }

    /**
     * An S3 client pointed at whatever service the settings name. Railway's object storage,
     * Cloudflare R2 and MinIO all need the endpoint set; AWS itself works with it left empty.
     */
    private S3Client s3Client() {
        StorageProperties.S3 s3 = storageProperties.s3();
        require(s3.bucket(), "erp.storage.s3.bucket");
        require(s3.accessKeyId(), "erp.storage.s3.access-key-id");
        require(s3.secretAccessKey(), "erp.storage.s3.secret-access-key");

        var builder = S3Client.builder()
                // small blocking calls, and it reports a rejected upload properly
                .httpClient(ApacheHttpClient.create())
                .region(Region.of(StringUtils.hasText(s3.region()) ? s3.region() : "auto"))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(s3.accessKeyId(), s3.secretAccessKey())))
                // bucket in the path rather than the hostname: what a custom endpoint expects,
                // and what avoids needing DNS for every bucket name
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(s3.pathStyleAccess())
                        .build());

        if (StringUtils.hasText(s3.endpoint())) {
            builder.endpointOverride(URI.create(s3.endpoint()));
        }
        return builder.build();
    }

    /**
     * Fails at startup rather than on the first upload, naming the setting that is missing.
     */
    private static void require(String value, String property) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalStateException(property + " must be set when erp.storage.type is s3");
        }
    }
}
