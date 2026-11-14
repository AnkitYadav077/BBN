package D.A.P.ERP.service.mail;

import D.A.P.ERP.config.MailOrderProperties;
import D.A.P.ERP.config.StorageConfig;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.service.storage.ImageStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * Keeps the files that came with an order mail.
 * <p>
 * They go in the same bucket the SKU images go in, but <strong>beside</strong> them and not
 * underneath: one bucket means one set of credentials, one backup and one bill, while two
 * prefixes keep two unrelated kinds of file apart. Locally that is a folder beside the SKU
 * image folder; in production a second prefix at the top of the same bucket.
 * <p>
 * Which is why this has a store of its own rather than borrowing the images' one. The store
 * puts everything under the prefix it was built with, so writing through the images' store put
 * order documents inside {@code SKU Image/} - a path that worked perfectly and was in the
 * wrong place.
 * <p>
 * Only the documents an order can arrive in are kept. A mail body is not stored here at all - it
 * goes in the database, because it is text we already hold and a file nobody would ever open.
 */
@Slf4j
@Service
public class MailAttachmentStorageService {

    private final ImageStore imageStore;
    private final MailOrderProperties properties;

    // written out rather than left to Lombok because the qualifier has to reach the constructor
    // parameter, and Lombok does not carry annotations across to one
    public MailAttachmentStorageService(
            @Qualifier(StorageConfig.MAIL_ATTACHMENT_STORE) ImageStore imageStore,
            MailOrderProperties properties) {
        this.imageStore = imageStore;
        this.properties = properties;
    }

    /**
     * Writes the file and says where it went.
     *
     * @param sequence which attachment of the mail this is, counted from 1. It goes in front of
     *                 the name because a mail can carry two files called {@code order.pdf} and
     *                 the second must not land on top of the first.
     */
    public String store(String mailOrderUid, int sequence, String fileName, byte[] bytes,
                        String contentType) {
        long maxBytes = properties.maxAttachmentSize().toBytes();
        if (bytes.length > maxBytes) {
            throw new BadRequestException("Attachment " + fileName + " is "
                    + bytes.length / (1024 * 1024) + " MB; the limit is "
                    + maxBytes / (1024 * 1024) + " MB");
        }

        // relative to this store's own prefix, which it adds itself - always forward slashes,
        // so a path written on Windows still reads on Linux and in a bucket
        String path = mailOrderUid + "/" + sequence + "-" + cleanFileName(fileName);
        imageStore.put(path, bytes, StringUtils.hasText(contentType)
                ? contentType : "application/octet-stream");
        log.info("Mail attachment stored: mailOrderUid={}, file={}, path={}, bytes={}",
                mailOrderUid, fileName, path, bytes.length);

        return path;
    }

    public byte[] read(String path) {
        return imageStore.get(path);
    }

    public boolean exists(String path) {
        return imageStore.exists(path);
    }

    /**
     * Deletes a stored file. One already gone is not an error: the row is on its way out either
     * way.
     */
    public void delete(String path) {
        imageStore.delete(path);
    }

    /**
     * Keeps the name the sender gave the file but drops anything that would steer the write
     * somewhere else: {@code ../../etc/order.pdf} becomes {@code order.pdf}.
     */
    private static String cleanFileName(String fileName) {
        String name = StringUtils.getFilename(
                (fileName == null ? "" : fileName).replace('\\', '/'));
        if (!StringUtils.hasText(name) || name.equals(".") || name.equals("..")) {
            return "attachment";
        }
        // spaces and the rest survive a bucket key perfectly well; only the separators matter
        return name.length() > 180 ? name.substring(name.length() - 180) : name;
    }
}
