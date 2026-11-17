package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import D.A.P.ERP.enums.MailOrderStatus;
import D.A.P.ERP.enums.OrderSourceType;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import org.hibernate.annotations.BatchSize;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * One order mail, read and taken apart, waiting for someone to approve it.
 * <p>
 * This is a staging row, not an order. Nothing here is an SR order until an admin presses
 * approve, and then {@link #srOrder} says which one it became. Until that moment the row can be
 * edited freely: that is the whole point of it, because the extraction is a reading of someone
 * else's document and a reading can be wrong.
 * <p>
 * Every field the buyer wrote is kept twice - once as the text that was in the mail
 * ({@link #buyerNameText}) and once as the master it was matched to ({@link #buyer}). The text
 * is what the mail said and never changes; the link is our answer and can be corrected. Without
 * the text, an admin looking at a wrong match would have no way of seeing what it was meant to
 * be.
 */
@Entity
@Table(name = "mail_order")
@Getter
@Setter
@NoArgsConstructor
public class MailOrder extends BaseEntity {

    /**
     * Gmail's own id for the message. Unique, and that uniqueness is what makes the whole
     * pipeline safe to run twice: Gmail's push notifications are delivered at least once, so the
     * same mail does arrive again, and the second insert is refused by the database rather than
     * creating a second order.
     */
    @Column(nullable = false, unique = true, length = 128)
    private String gmailMessageId;

    @Column(length = 128)
    private String gmailThreadId;

    @Column(length = 1000)
    private String subject;

    @Column(length = 320)
    private String fromAddress;

    @Column(length = 320)
    private String toAddress;

    private LocalDateTime receivedDate;

    /** Where the order text was found. Null until the mail has been looked at. */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private OrderSourceType sourceType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private MailOrderStatus status = MailOrderStatus.RECEIVED;

    /**
     * Why the status is what it is, in words an admin can read: which field was missing, which
     * buyer did not match, what the file did when it was opened.
     */
    @Column(length = 1000)
    private String statusReason;

    /**
     * The text of the mail itself, kept only when the order was written in the body. An order
     * that came as a file is in the bucket instead, and its text is on the attachment row.
     */
    @Column(columnDefinition = "LONGTEXT")
    private String bodyText;

    /**
     * Exactly what the extraction returned, before anything was matched to a master or edited.
     * Kept so that a wrong order can always be traced back to whether the reading was wrong or
     * the matching was.
     */
    @Column(columnDefinition = "LONGTEXT")
    private String extractedJson;

    // ----------------------------------------------------------------- the order itself

    /** The buyer's name as the mail wrote it. */
    @Column(length = 300)
    private String buyerNameText;

    /** The buyer it was matched to, or null when no master matched and an admin must choose. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "buyer_id")
    private BuyerMaster buyer;

    @Column(length = 100)
    private String currencyText;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "currency_id")
    private CurrencyMaster currency;

    /** The buyer's own order number, which is what an SR order is filed under. */
    @Column(length = 100)
    private String buyerOrderNo;

    private LocalDate orderDate;

    private LocalDate deliveryBy;

    private LocalDate exFactory;

    /**
     * The three internal people on an SR order. A buyer's mail never names them, so they arrive
     * null and an admin sets them here before approving if they want them on the order.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "merchandiser_id")
    private UserMaster merchandiser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "marketing_head_id")
    private UserMaster marketingHead;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_head_id")
    private UserMaster productHead;

    /** The SR order this became, once it was approved. Null before that. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sr_order_id")
    private SROrder srOrder;

    // ----------------------------------------------------------------- what the extraction cost

    @Column(length = 100)
    private String aiModel;

    private Long aiInputTokens;

    private Long aiOutputTokens;

    /** When the extraction finished, whatever it decided. */
    private LocalDateTime processedAt;

    // ----------------------------------------------------------------- children

    @OneToMany(mappedBy = "mailOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lineOrder, id")
    @BatchSize(size = 50)
    private List<MailOrderItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "mailOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    @BatchSize(size = 50)
    private List<MailOrderAttachment> attachments = new ArrayList<>();

    /**
     * The fields the reading was not sure about, in the order a screen would walk them: the
     * order's own first, then line by line.
     * <p>
     * Only the ones under the threshold are here - a field read with certainty needs nothing
     * said about it. Rebuilt from scratch every time the mail is read, like the lines are.
     */
    @OneToMany(mappedBy = "mailOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lineOrder, id")
    @BatchSize(size = 50)
    private List<MailOrderFieldConfidence> lowConfidenceFields = new ArrayList<>();

    public void addItem(MailOrderItem item) {
        item.setMailOrder(this);
        item.setLineOrder(items.size() + 1);
        items.add(item);
    }

    public void addAttachment(MailOrderAttachment attachment) {
        attachment.setMailOrder(this);
        attachments.add(attachment);
    }

    /**
     * Throws away the extracted lines and puts these in their place, renumbering as it goes.
     * Used when a mail is read again.
     */
    /**
     * Throws away what the last reading was unsure about and puts this in its place. Used when a
     * mail is read again, so a second reading cannot leave the first one's doubts behind.
     */
    public void replaceLowConfidenceFields(List<MailOrderFieldConfidence> fields) {
        lowConfidenceFields.forEach(field -> field.setMailOrder(null));
        lowConfidenceFields.clear();
        fields.forEach(field -> {
            field.setMailOrder(this);
            lowConfidenceFields.add(field);
        });
    }

    public void replaceItems(List<MailOrderItem> newItems) {
        items.forEach(item -> item.setMailOrder(null));
        items.clear();
        newItems.forEach(this::addItem);
    }

    /**
     * Drops the line from the list, which deletes its row because the list uses orphanRemoval.
     */
    public void removeItem(MailOrderItem item) {
        items.remove(item);
        item.setMailOrder(null);
    }
}
