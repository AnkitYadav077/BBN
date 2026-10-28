package D.A.P.ERP.config;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

/**
 * Where uploaded files are written and what is allowed in.
 * <p>
 * {@code type} picks the backend: a folder on disk for local work, an S3 bucket in production.
 * Either way {@code skuImageDir} is what the images sit under - a folder name on disk, a key
 * prefix in the bucket - and what the database stores is the path below it, so the same rows
 * read correctly against both.
 */
@Validated
@ConfigurationProperties(prefix = "erp.storage")
public record StorageProperties(
        @NotNull Type type,
        @NotNull String skuImageDir,
        @NotNull DataSize maxImageSize,
        @DecimalMin("0.0") @DecimalMax("1.0") float webpQuality,
        @NotNull S3 s3
) {

    public enum Type {
        LOCAL,
        S3
    }

    /**
     * Credentials for any S3 compatible bucket. Railway's object storage panel shows all five
     * values; so does Cloudflare R2, MinIO or AWS itself.
     * <p>
     * Only read when {@code type} is {@code S3}, so they stay empty in local development.
     */
    public record S3(
            String endpoint,
            String region,
            String bucket,
            String accessKeyId,
            String secretAccessKey,
            boolean pathStyleAccess
    ) {
    }
}
