package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A file that came with an order mail. The file itself goes in the same bucket the SKU images
 * go in, under its own prefix, and this row remembers where.
 * <p>
 * Only the formats an order can actually arrive in are stored - PDF, Excel, Word. A signature
 * image or a logo in the mail is not an order and is not worth keeping, so it is skipped.
 */
@Entity
@Table(name = "mail_order_attachment")
@Getter
@Setter
@NoArgsConstructor
public class MailOrderAttachment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mail_order_id", nullable = false)
    private MailOrder mailOrder;

    @Column(nullable = false, length = 255)
    private String fileName;

    @Column(length = 150)
    private String contentType;

    private Long sizeBytes;

    /**
     * Where the file sits in the bucket, relative to the storage root - the same kind of path
     * the SKU images use, so the rows read correctly whether the app is on a local folder or on
     * S3.
     */
    @Column(length = 500)
    private String storagePath;

    /**
     * The text that came out of the file. Kept because it is what the extraction actually read:
     * if the order comes out wrong, this says whether the file was read badly or understood
     * badly.
     */
    @Column(columnDefinition = "LONGTEXT")
    private String extractedText;

    /**
     * True for the file the order was taken from. A mail may carry several files - the order and
     * a size chart, say - and only one of them is the order.
     */
    @Column(nullable = false)
    private boolean orderSource;

    /**
     * Why this file has no text, when it has none: a scan with no text layer, a format we do not
     * read, a file that would not open. Null when it was read normally.
     */
    @Column(length = 500)
    private String skippedReason;
}
