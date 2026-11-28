package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * How much of one item there is, and where it stands. Only {@link #totalQty} is entered; the other
 * four are worked out and saved by StockService whenever anything that feeds them changes:
 * <pre>
 *   inStock   = totalQty - inUse          what is physically here
 *   reserved  = approved rent order qty - qty sent out
 *   available = inStock - reserved        what can still be promised
 *   inUse     = qty sent out on goods outward challans - qty back on goods inward (return) challans
 * </pre>
 * Example, road with a total of 100: an approved order of 40 makes reserved 40 and available 60;
 * a second of 10 makes reserved 50 and available 50, while inStock stays 100 until the goods go out.
 */
@Entity
@Table(name = "stock")
@Getter
@Setter
@NoArgsConstructor
public class Stock extends BaseEntity {

    // one stock row per item
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false, unique = true)
    private ItemMaster item;

    // the only figure entered by hand: everything of this item the business owns
    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal totalQty;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal inStock = BigDecimal.ZERO;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal reserved = BigDecimal.ZERO;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal available = BigDecimal.ZERO;

    // sent out on goods outward challans and not yet back on a goods inward (return) challan
    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal inUse = BigDecimal.ZERO;

    // when someone last changed the total by hand; empty if it is still the total it was entered
    // with. Not lastModifiedDate, which also moves every time an order reserves stock
    private LocalDateTime totalQtyEditedAt;

    /**
     * Sets the four worked-out figures from totalQty and the two counted from orders and challans.
     *
     * @param reservedQty approved rent order qty not yet sent out
     * @param inUseQty    qty sent out on goods outward challans
     */
    public void recalculate(BigDecimal reservedQty, BigDecimal inUseQty) {
        reserved = reservedQty;
        inUse = inUseQty;
        inStock = totalQty.subtract(inUse);
        available = inStock.subtract(reserved);
    }
}
