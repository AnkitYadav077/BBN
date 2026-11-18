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

import java.math.BigDecimal;

/**
 * One line of an order mail: what the buyer asked for, as they wrote it, and which SKU we think
 * they meant.
 * <p>
 * The text columns are the buyer's words and are never overwritten. {@link #sku} is our answer,
 * and an admin can change it before approving. Keeping both is what lets someone see that
 * "COTTON RUG 4X6" was matched to the wrong SKU - with only the link there would be nothing to
 * compare against.
 */
@Entity
@Table(name = "mail_order_item")
@Getter
@Setter
@NoArgsConstructor
public class MailOrderItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mail_order_id", nullable = false)
    private MailOrder mailOrder;

    /**
     * 1, 2, 3 ... the order the lines were written in. Kept because the order of lines in the
     * buyer's document is itself information: someone checking the extraction against the PDF
     * reads them side by side.
     */
    @Column(nullable = false)
    private Integer lineOrder;

    // ----------------------------------------------------------------- as the mail wrote it

    @Column(length = 200)
    private String itemCodeText;

    @Column(length = 500)
    private String itemNameText;

    @Column(length = 200)
    private String sizeText;

    @Column(length = 200)
    private String colourText;

    @Column(length = 100)
    private String unitText;

    // ----------------------------------------------------------------- what we matched it to

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sku_id")
    private SKUMaster sku;

    /**
     * The colour master {@link #colourText} was matched to, or null when the order named a
     * colour we do not hold - or named none.
     * <p>
     * Both sides are kept for the same reason the buyer keeps both: the screen shows the word
     * beside the row so a wrong match is visible. The row is what a SKU created on approval
     * carries, so a mail-made SKU ends up exactly like a hand-made one, holding an id rather
     * than a word.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "colour_id")
    private ColourMaster colour;

    /** The size master {@link #sizeText} was matched to. Same rule as the colour above. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "size_id")
    private SizeMaster size;

    /**
     * True when approving this mail is what created the SKU, rather than finding one. It marks
     * a SKU that holds only what the mail said and has none of the details - size, colour, GSM,
     * stages - that someone still has to fill in before it can be made.
     */
    @Column(nullable = false)
    private boolean skuAutoCreated;

    /**
     * Who is responsible for producing this SKU, carried straight through to the SR order's own
     * line when the mail is approved.
     * <p>
     * It is on the line and not only on the order because an order of four SKUs can have four
     * different people behind it - that is the whole reason {@link OrderedItem} has one. The
     * reading never fills it in: a buyer's order does not name our staff, so it is null until an
     * admin sets it, and null is a perfectly good answer.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "prod_head_id")
    private UserMaster prodHead;

    @Column(precision = 18, scale = 3)
    private BigDecimal qty;

    @Column(precision = 18, scale = 4)
    private BigDecimal rate;

    @Column(length = 500)
    private String remarks;

    /**
     * The piece of the document this line was read from, quoted. It is what an admin checks the
     * numbers against without opening the PDF, and what shows whether a wrong quantity came from
     * a misreading or from the buyer writing it that way.
     */
    @Column(length = 1000)
    private String evidence;
}
