package D.A.P.ERP.service;

import D.A.P.ERP.config.StorageProperties;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.service.storage.ImageStore;
import com.luciad.imageio.webp.CompressionType;
import com.luciad.imageio.webp.WebPWriteParam;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import java.util.Locale;

/**
 * Reads an uploaded picture, converts it to WebP and hands it to the {@link ImageStore} to keep.
 * <p>
 * Nothing above this class knows what format the file ends up in, and nothing in it knows where
 * the file goes: the store is a folder on disk locally and an S3 bucket in production, chosen by
 * {@code erp.storage.type}. The paths it returns are relative to whichever root that is, so the
 * rows it writes read correctly against either.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImageStorageService {

    public static final String WEBP_FORMAT = "webp";
    private static final String WEBP_MIME_TYPE = "image/webp";
    private static final long BYTES_PER_MB = 1024L * 1024L;

    private final StorageProperties storageProperties;
    private final ImageStore imageStore;

    /**
     * What one converted image turned into: where it was written and how big both sides of the
     * conversion were.
     */
    public record StoredImage(
            String originalFileName,
            String originalFormat,
            String convertedFileName,
            String convertedFormat,
            String imagePath,
            long originalSizeBytes,
            long convertedSizeBytes
    ) {
    }

    /**
     * Fails at startup rather than on the first upload if this machine has no WebP encoder.
     */
    @PostConstruct
    void checkEncoder() {
        if (!ImageIO.getImageWritersByMIMEType(WEBP_MIME_TYPE).hasNext()) {
            // the native encoder ships with the library, so this only happens on an architecture
            // it has no binary for
            throw new IllegalStateException("No WebP encoder is available on this platform, "
                    + "so uploaded images cannot be converted");
        }
    }

    /**
     * Converts the upload to WebP and stores it at {@code <subFolder>/<name>.webp}, replacing
     * whatever was there under the same path.
     *
     * @throws BadRequestException if the file is missing, over the size limit, or not an image
     */
    public StoredImage store(MultipartFile file, String subFolder) {
        validate(file);

        String originalFileName = cleanFileName(file.getOriginalFilename());
        String originalFormat = extensionOf(originalFileName);
        String convertedFileName = baseNameOf(originalFileName) + "." + WEBP_FORMAT;

        byte[] webp = toWebp(read(file), originalFileName);

        // always forward slashes, so a path written on Windows still reads on Linux and in a bucket
        String imagePath = subFolder + "/" + convertedFileName;
        imageStore.put(imagePath, webp, WEBP_MIME_TYPE);

        log.info("Image stored: path={}, originalSize={} bytes, convertedSize={} bytes", imagePath,
                file.getSize(), webp.length);

        return new StoredImage(originalFileName, originalFormat, convertedFileName, WEBP_FORMAT,
                imagePath, file.getSize(), webp.length);
    }

    /**
     * The bytes of a stored image, for serving it back.
     */
    public byte[] read(String imagePath) {
        return imageStore.get(imagePath);
    }

    /**
     * Deletes a stored image. One that is already gone is not an error: the row is on its way
     * out either way.
     */
    public void delete(String imagePath) {
        imageStore.delete(imagePath);
    }

    public boolean exists(String imagePath) {
        return imageStore.exists(imagePath);
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Image file is required");
        }
        long maxBytes = storageProperties.maxImageSize().toBytes();
        if (file.getSize() > maxBytes) {
            throw new BadRequestException("Image is " + megabytes(file.getSize()) + " MB; the limit is "
                    + megabytes(maxBytes) + " MB");
        }
        if (!StringUtils.hasText(file.getOriginalFilename())) {
            throw new BadRequestException("Image file must have a name");
        }
    }

    /**
     * Decodes the upload. Anything ImageIO can read is accepted - JPG, JPEG, PNG and the rest -
     * and the decode is what proves the file really is an image, whatever it is named.
     */
    private BufferedImage read(MultipartFile file) {
        BufferedImage image;
        try (InputStream in = file.getInputStream()) {
            image = ImageIO.read(in);
        } catch (IOException e) {
            throw new BadRequestException("Could not read the uploaded image: " + e.getMessage());
        }
        if (image == null) {
            throw new BadRequestException("File " + file.getOriginalFilename()
                    + " is not an image, or is in a format this server cannot read");
        }
        return image;
    }

    private byte[] toWebp(BufferedImage image, String fileName) {
        ImageWriter writer = webpWriter();
        WebPWriteParam param = new WebPWriteParam(writer.getLocale());
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        param.setCompressionType(CompressionType.Lossy);
        param.setCompressionQuality(storageProperties.webpQuality());

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ImageOutputStream out = ImageIO.createImageOutputStream(bytes)) {
            writer.setOutput(out);
            writer.write(null, new IIOImage(withoutIndexedColours(image), null, null), param);
        } catch (IOException e) {
            throw new BadRequestException("Could not convert " + fileName + " to WebP: " + e.getMessage());
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }

    /**
     * The WebP encoder only takes plain RGB or ARGB pixels, so a paletted or greyscale image -
     * which is what a small PNG or a scanned photo often is - gets redrawn first. Images that are
     * already RGB or ARGB are handed over untouched.
     */
    private static BufferedImage withoutIndexedColours(BufferedImage image) {
        if (image.getType() == BufferedImage.TYPE_INT_RGB || image.getType() == BufferedImage.TYPE_INT_ARGB) {
            return image;
        }
        boolean hasAlpha = image.getColorModel().hasAlpha();
        BufferedImage converted = new BufferedImage(image.getWidth(), image.getHeight(),
                hasAlpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        var graphics = converted.createGraphics();
        try {
            graphics.drawImage(image, 0, 0, null);
        } finally {
            graphics.dispose();
        }
        return converted;
    }

    private static ImageWriter webpWriter() {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByMIMEType(WEBP_MIME_TYPE);
        if (!writers.hasNext()) {
            throw new IllegalStateException("No WebP encoder is available on this platform");
        }
        return writers.next();
    }

    /**
     * Keeps the name the user gave the file but drops anything that would steer the write
     * somewhere else: "../../etc/rugs.jpg" becomes "rugs.jpg".
     */
    private static String cleanFileName(String fileName) {
        String name = StringUtils.getFilename(fileName.replace('\\', '/'));
        if (!StringUtils.hasText(name) || name.equals(".") || name.equals("..")) {
            throw new BadRequestException("Image file name is not usable: " + fileName);
        }
        return name;
    }

    private static String extensionOf(String fileName) {
        String extension = StringUtils.getFilenameExtension(fileName);
        return extension == null ? "" : extension.toLowerCase(Locale.ROOT);
    }

    private static String baseNameOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot <= 0 ? fileName : fileName.substring(0, dot);
    }

    // 2.5, 10.0 ... one decimal is enough to tell someone their file is too big
    private static String megabytes(long bytes) {
        return String.format(Locale.ROOT, "%.1f", (double) bytes / BYTES_PER_MB);
    }
}
