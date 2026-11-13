package D.A.P.ERP.service.mail;

import D.A.P.ERP.config.MailOrderProperties;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.service.storage.ImageStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * Keeps the files that came with an order mail.
 * <p>
 * They go in the same bucket the SKU images go in, under their own prefix. That is on purpose:
 * one bucket means one set of credentials, one backup and one bill, and the store underneath is
 * a plain byte store that never cared what it was holding. Locally that prefix is a folder
 * beside the SKU images; in production it is a key prefix in the same bucket.
 * <p>
 * Only the documents an order can arrive in are kept. A mail body is not stored here at all - it
 * goes in the database, because it is text we already hold and a file nobody would ever open.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MailAttachmentStorageService {

    private final ImageStore imageStore;
    private final MailOrderProperties properties;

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

        // always forward slashes, so a path written on Windows still reads on Linux and in a bucket
        String path = properties.attachmentDir() + "/" + mailOrderUid + "/"
                + sequence + "-" + cleanFileName(fileName);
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
