package D.A.P.ERP.service.storage;

import D.A.P.ERP.config.StorageProperties;
import D.A.P.ERP.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.util.unit.DataSize;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * The keys this store builds decide where every production image lands, and a wrong prefix would
 * only show up against a real bucket, so they are pinned here.
 */
class S3ImageStoreTest {

    private static final String PATH = "01M5VJ1PRRG40XHDX59SHWDMDV/rugs.webp";

    private final S3Client client = mock(S3Client.class);

    private S3ImageStore store(String prefix) {
        return new S3ImageStore(client, new StorageProperties(StorageProperties.Type.S3, prefix,
                DataSize.ofMegabytes(10), 0.8f,
                new StorageProperties.S3("https://t3.storageapi.dev", "auto", "my-bucket",
                        "key", "secret", true)));
    }

    @Test
    void putsTheObjectUnderThePrefixAsWebp() {
        store("SKU Image").put(PATH, new byte[]{1, 2, 3}, "image/webp");

        ArgumentCaptor<PutObjectRequest> request = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(client).putObject(request.capture(), any(RequestBody.class));
        assertThat(request.getValue().bucket()).isEqualTo("my-bucket");
        assertThat(request.getValue().key()).isEqualTo("SKU Image/" + PATH);
        assertThat(request.getValue().contentType()).isEqualTo("image/webp");
    }

    @Test
    void anEmptyPrefixPutsTheObjectAtTheRootOfTheBucket() {
        store("").delete(PATH);

        ArgumentCaptor<DeleteObjectRequest> request = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(client).deleteObject(request.capture());
        assertThat(request.getValue().key()).isEqualTo(PATH);
    }

    @Test
    void straySlashesOnThePrefixDoNotDoubleUpInTheKey() {
        store("/sku-image/").put(PATH, new byte[]{1}, "image/webp");

        ArgumentCaptor<PutObjectRequest> request = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(client).putObject(request.capture(), any(RequestBody.class));
        assertThat(request.getValue().key()).isEqualTo("sku-image/" + PATH);
    }

    @Test
    void refusesAPathThatWouldClimbOutOfThePrefix() {
        S3ImageStore store = store("SKU Image");

        assertThatThrownBy(() -> store.get("../../secrets.webp"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("outside the storage folder");
        assertThatThrownBy(() -> store.get("01M5V/../../secrets.webp"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("outside the storage folder");
    }

    @Test
    void saysWhereItPutsThings() {
        assertThat(store("SKU Image").describe()).isEqualTo("the bucket my-bucket under SKU Image/");
    }
}
