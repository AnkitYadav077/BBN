package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.RentOrderFields;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * An approved rent order. Nothing reaches this table, or its lines, except by an ADMIN or
 * SUPER_ADMIN approving a {@link RentOrderRequest}: a new order is a request until it is
 * approved, and an edit to an approved order is a request until that is approved too.
 * <p>
 * Shown to people as {@link #ORDER_PREFIX} plus the database id, e.g. SR-1.
 */
@Entity
@Table(name = "rent_order")
@Getter
@Setter
@NoArgsConstructor
public class RentOrder extends RentOrderFields {

    public static final String ORDER_PREFIX = "SR-";

    // every row here has been approved; the column says so in the data itself, for anyone reading
    // the table without the code
    @Column(name = "is_approved", nullable = false)
    private boolean approved = true;

    // who approved the version of the order that is here now, and when; an approved edit moves
    // both on
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "approved_by_id", nullable = false)
    private UserMaster approvedBy;

    @Column(nullable = false)
    private LocalDateTime approvedAt;

    @OneToMany(mappedBy = "rentOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<RentOrderItem> items = new ArrayList<>();

    public void addItem(RentOrderItem item) {
        item.setRentOrder(this);
        items.add(item);
    }

    public void removeItem(RentOrderItem item) {
        items.remove(item);
        item.setRentOrder(null);
    }

    /**
     * What people call this order, e.g. "SR-1". Null until it has been saved.
     */
    public String getOrderNo() {
        return orderNo(getId());
    }

    public static String orderNo(Long id) {
        return id == null ? null : ORDER_PREFIX + id;
    }

    public BigDecimal getTotalAmount() {
        return items.stream()
                .map(RentOrderItem::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
