package D.A.P.ERP.service.storage;

import D.A.P.ERP.exception.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

/**
 * Keeps files in an S3 bucket - Railway's object storage, or any other service that speaks S3.
 * <p>
 * Keys are {@code <prefix>/<the stored path>}, so what the database holds is the same string
 * either backend writes and neither one's rows are tied to the other.
 * <p>
 * The prefix is given to it rather than read from the settings, because there is more than one
 * of these: SKU images sit under theirs and order documents under theirs, side by side at the
 * top of the bucket. A store that knew its own prefix could only ever be one of them - and
 * putting order documents through the images' store is what once filed them underneath the
 * images rather than next to them.
 */
@Slf4j
public class S3ImageStore implements ImageStore {

    private final S3Client client;
    private final String bucket;
    private final String prefix;

    public S3ImageStore(S3Client client, String bucket, String prefix) {
        this.client = client;
        this.bucket = bucket;
        this.prefix = trimSlashes(prefix);
    }

    @Override
    public void put(String path, byte[] bytes, String contentType) {
        client.putObject(PutObjectRequest.builder()
                        .bucket(bucket)
                        .key(key(path))
                        .contentType(contentType)
                        .build(),
                RequestBody.fromBytes(bytes));
    }

    @Override
    public byte[] get(String path) {
        return client.getObjectAsBytes(GetObjectRequest.builder()
                        .bucket(bucket)
                        .key(key(path))
                        .build())
                .asByteArray();
    }

    @Override
    public void delete(String path) {
        client.deleteObject(DeleteObjectRequest.builder()
                .bucket(bucket)
                .key(key(path))
                .build());
        // S3 reports no difference between deleting an object and deleting nothing
        log.info("Image deleted: path={}", path);
    }

    @Override
    public boolean exists(String path) {
        try {
            client.headObject(HeadObjectRequest.builder()
                    .bucket(bucket)
                    .key(key(path))
                    .build());
            return true;
        } catch (NoSuchKeyException e) {
            return false;
        } catch (S3Exception e) {
            // some S3 compatible services answer a missing key with a bare 404 rather than the
            // typed error, so the status is checked as well
            if (e.statusCode() == 404) {
                return false;
            }
            throw e;
        }
    }

    @Override
    public String describe() {
        return "the bucket " + bucket + " under " + prefix + "/";
    }

    /**
     * Builds the object key, refusing anything that would climb out of the prefix.
     */
    private String key(String path) {
        String cleaned = trimSlashes(path.replace('\\', '/'));
        if (cleaned.isEmpty() || cleaned.equals("..") || cleaned.startsWith("../") || cleaned.contains("/../")) {
            throw new BadRequestException("Image path is outside the storage folder: " + path);
        }
        return prefix.isEmpty() ? cleaned : prefix + "/" + cleaned;
    }

    private static String trimSlashes(String value) {
        String trimmed = value.replace('\\', '/').trim();
        while (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }
}
