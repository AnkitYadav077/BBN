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
 * One field the reading was not sure it had read right.
 * <p>
 * The model scores itself on every field that becomes part of the SR order, and the ones that
 * come back under {@code erp.mail-order.ai.confidence-threshold} are written here. The rest are
 * not: a field read with certainty needs nothing said about it, and a row per score would be
 * three hundred rows a mail that nobody would ever read.
 * <p>
 * Nothing is lost by keeping only these. The model's whole reply, every score included, is
 * already held on {@code mail_order.extracted_json} - so a threshold changed later can still be
 * answered for a mail read under the old one, by reading the JSON rather than these rows. These
 * rows are the <em>answer</em> to a question the screen asks constantly: what should a person
 * look at.
 * <p>
 * The value is copied in rather than looked up. It is a snapshot of what was read, the same way
 * {@link MailOrderItem#getEvidence()} is, and it stays true after an admin corrects the field -
 * which is the point. "We read 1500, somebody changed it to 150" is worth being able to see.
 * <p>
 * There is no API of its own. These rows appear when a mail is read and go when it is deleted.
 */
@Entity
@Table(name = "mail_order_low_confidence")
@Getter
@Setter
@NoArgsConstructor
public class MailOrderFieldConfidence extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mail_order_id", nullable = false)
    private MailOrder mailOrder;

    /**
     * Which line of the order the field belongs to, or null when it is the order's own - the
     * buyer, the order number, the dates.
     * <p>
     * The line number rather than a link to the line, because the lines are rewritten whole every
     * time the mail is read and a link would have to be rebuilt with them. The number is stable
     * and is what the screen shows anyway.
     */
    @Column(name = "line_order")
    private Integer lineOrder;

    /**
     * The field's name as the extraction knows it - {@code buyerName}, {@code qty}. The screen
     * highlights the input of the same name, so these are the names the API uses, not labels.
     *
     * @see D.A.P.ERP.service.mail.ai.ConfidenceFields the list these come from
     */
    @Column(nullable = false, length = 50)
    private String fieldName;

    /** What was read, as text, so the row reads on its own. Null when the reading found nothing. */
    @Column(length = 500)
    private String valueText;

    /** 0 to 100. How sure the reading was that this is what the document says. */
    @Column(nullable = false)
    private int confidence;
}
