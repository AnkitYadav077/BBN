package D.A.P.ERP.config;

import D.A.P.ERP.service.storage.ImageStore;
import D.A.P.ERP.service.storage.LocalImageStore;
import D.A.P.ERP.service.storage.S3ImageStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.apache.ApacheHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;

import java.net.URI;

/**
 * Builds the one {@link ImageStore} the app runs with, picked by {@code erp.storage.type}:
 * a folder on disk for local work, an S3 bucket in production.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class StorageConfig {

    private final StorageProperties storageProperties;

    @Bean
    public ImageStore imageStore() {
        ImageStore store = storageProperties.type() == StorageProperties.Type.S3
                ? new S3ImageStore(s3Client(), storageProperties)
                : new LocalImageStore(storageProperties);
        log.info("SKU images will be stored in {} as WebP at quality {}", store.describe(),
                storageProperties.webpQuality());

        return store;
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
