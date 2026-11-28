package D.A.P.ERP.entity.core;

import D.A.P.ERP.entity.ItemMaster;
import jakarta.persistence.Column;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * What a rent line holds, shared by the approved line (RentOrderItem) and the line waiting for
 * approval (RentOrderRequestItem), so the two can never drift apart.
 */
@MappedSuperclass
@Getter
@Setter
public abstract class RentLineFields extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private ItemMaster item;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal qty;

    // the rent for one piece for one day
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal ratePerDay;

    // qty x rate per day x estimated days; worked out here, never sent in
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    // can differ from the order's, e.g. one piece kept longer than the rest
    @Column(nullable = false)
    private Integer estimatedDays;

    // when this item came back; empty until it does
    private LocalDate returnDate;

    /**
     * Sets {@link #amount} from the quantity, the rate and the days.
     */
    public void recalculateAmount() {
        amount = qty.multiply(ratePerDay)
                .multiply(BigDecimal.valueOf(estimatedDays))
                .setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Copies every line field from another line, and the amount with them.
     */
    public void copyLineFrom(RentLineFields other) {
        item = other.getItem();
        qty = other.getQty();
        ratePerDay = other.getRatePerDay();
        estimatedDays = other.getEstimatedDays();
        returnDate = other.getReturnDate();
        amount = other.getAmount();
    }
}
