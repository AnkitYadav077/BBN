package D.A.P.ERP.service;

import D.A.P.ERP.config.StorageProperties;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.service.storage.LocalImageStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Proves the uploads really are converted and written as WebP, because the encoder is a native
 * library and a missing binary would otherwise only show up on the first upload in production.
 */
class ImageStorageServiceTest {

    private static final String SKU_UID = "01M5VJ1PRRG40XHDX59SHWDMDV";

    // these tests run against the folder backend, so the bucket settings are never read
    private static final StorageProperties.S3 NO_S3 =
            new StorageProperties.S3(null, null, null, null, null, true);

    @TempDir
    Path folder;

    private ImageStorageService service(DataSize maxSize) {
        StorageProperties properties = new StorageProperties(StorageProperties.Type.LOCAL,
                folder.toString(), maxSize, 0.8f, NO_S3);
        ImageStorageService service = new ImageStorageService(properties, new LocalImageStore(properties.skuImageDir()));
        service.checkEncoder();
        return service;
    }

    @Test
    void convertsAJpegToWebpAndFilesItUnderTheSku() throws IOException {
        ImageStorageService service = service(DataSize.ofMegabytes(10));
        byte[] jpeg = image("jpg", 800, 600);

        ImageStorageService.StoredImage stored =
                service.store(new MockMultipartFile("image", "rugs.jpg", "image/jpeg", jpeg), SKU_UID);

        assertThat(stored.originalFileName()).isEqualTo("rugs.jpg");
        assertThat(stored.originalFormat()).isEqualTo("jpg");
        assertThat(stored.convertedFileName()).isEqualTo("rugs.webp");
        assertThat(stored.convertedFormat()).isEqualTo("webp");
        assertThat(stored.imagePath()).isEqualTo(SKU_UID + "/rugs.webp");
        assertThat(stored.originalSizeBytes()).isEqualTo(jpeg.length);

        Path written = folder.resolve(SKU_UID).resolve("rugs.webp");
        assertThat(written).exists();
        assertThat(Files.size(written)).isEqualTo(stored.convertedSizeBytes());
        // "RIFF....WEBP" - the file really is WebP, not a renamed JPEG
        byte[] header = Files.readAllBytes(written);
        assertThat(new String(header, 0, 4)).isEqualTo("RIFF");
        assertThat(new String(header, 8, 4)).isEqualTo("WEBP");
    }

    @Test
    void convertsAPngWithTransparency() {
        ImageStorageService service = service(DataSize.ofMegabytes(10));

        ImageStorageService.StoredImage stored = service.store(
                new MockMultipartFile("image", "logo.PNG", "image/png", image("png", 64, 64)), SKU_UID);

        // the extension is kept as the user typed it, lower cased
        assertThat(stored.originalFormat()).isEqualTo("png");
        assertThat(stored.convertedFileName()).isEqualTo("logo.webp");
        assertThat(service.exists(stored.imagePath())).isTrue();
    }

    @Test
    void readsBackAndDeletesWhatItWrote() {
        ImageStorageService service = service(DataSize.ofMegabytes(10));
        ImageStorageService.StoredImage stored = service.store(
                new MockMultipartFile("image", "rugs.jpg", "image/jpeg", image("jpg", 40, 40)), SKU_UID);

        assertThat(service.read(stored.imagePath())).hasSize((int) stored.convertedSizeBytes());

        service.delete(stored.imagePath());
        assertThat(service.exists(stored.imagePath())).isFalse();
        // the SKU's folder goes too, now that it is empty
        assertThat(folder.resolve(SKU_UID)).doesNotExist();
        // deleting it twice is not an error
        service.delete(stored.imagePath());
    }

    @Test
    void refusesAFileOverTheSizeLimit() {
        ImageStorageService service = service(DataSize.ofKilobytes(1));

        assertThatThrownBy(() -> service.store(
                new MockMultipartFile("image", "rugs.jpg", "image/jpeg", image("jpg", 400, 400)), SKU_UID))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("the limit is");
    }

    @Test
    void refusesAFileThatIsNotAnImage() {
        ImageStorageService service = service(DataSize.ofMegabytes(10));

        assertThatThrownBy(() -> service.store(
                new MockMultipartFile("image", "rugs.jpg", "image/jpeg", "not a picture".getBytes()), SKU_UID))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("is not an image");
    }

    @Test
    void refusesAnEmptyUpload() {
        ImageStorageService service = service(DataSize.ofMegabytes(10));

        assertThatThrownBy(() -> service.store(
                new MockMultipartFile("image", "rugs.jpg", "image/jpeg", new byte[0]), SKU_UID))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("required");
    }

    @Test
    void stripsAPathOutOfTheUploadedName() {
        ImageStorageService service = service(DataSize.ofMegabytes(10));

        ImageStorageService.StoredImage stored = service.store(
                new MockMultipartFile("image", "../../etc/rugs.jpg", "image/jpeg", image("jpg", 40, 40)), SKU_UID);

        assertThat(stored.originalFileName()).isEqualTo("rugs.jpg");
        assertThat(stored.imagePath()).isEqualTo(SKU_UID + "/rugs.webp");
    }

    @Test
    void refusesToReadOutsideTheStorageFolder() {
        ImageStorageService service = service(DataSize.ofMegabytes(10));

        assertThatThrownBy(() -> service.read("../../secrets.webp"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("outside the storage folder");
    }

    /** A noisy picture, so the JPEG does not compress down to nothing. */
    private static byte[] image(String format, int width, int height) {
        BufferedImage image = new BufferedImage(width, height,
                "png".equalsIgnoreCase(format) ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            for (int x = 0; x < width; x += 4) {
                for (int y = 0; y < height; y += 4) {
                    graphics.setColor(new Color((x * 7) % 256, (y * 13) % 256, (x + y) % 256));
                    graphics.fillRect(x, y, 4, 4);
                }
            }
        } finally {
            graphics.dispose();
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, format, bytes);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return bytes.toByteArray();
    }

    /** Guards the helper above: the bytes it hands out must be readable pictures. */
    @Test
    void theTestFixtureReallyIsAnImage() throws IOException {
        assertThat(ImageIO.read(new ByteArrayInputStream(image("jpg", 20, 20)))).isNotNull();
        assertThat(ImageIO.read(new ByteArrayInputStream(image("png", 20, 20)))).isNotNull();
    }
}
