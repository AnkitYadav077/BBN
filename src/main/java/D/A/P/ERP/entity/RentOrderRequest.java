package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.RentOrderFields;
import D.A.P.ERP.enums.RequestStatus;
import D.A.P.ERP.enums.RequestType;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * A rent order waiting for approval: either a new order (CREATE) or a change to an approved one
 * (UPDATE). It holds the whole order as it should be - header and every line - so approving it is
 * one copy, and an approver sees exactly what they are signing off.
 * <p>
 * Who raised it is createdBy; who decided is decidedBy. Approved, rejected and cancelled requests
 * are kept as the order's history. Shown to people as {@link #REQUEST_PREFIX} plus the id, e.g. RQ-1.
 */
@Entity
@Table(name = "rent_order_request")
@Getter
@Setter
@NoArgsConstructor
public class RentOrderRequest extends RentOrderFields {

    public static final String REQUEST_PREFIX = "RQ-";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RequestType requestType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RequestStatus status = RequestStatus.PENDING;

    // UPDATE: the order being changed. CREATE: empty until approved, then the order it created.
    // Cleared if that order is later deleted; the request keeps its own copy of what it asked for
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rent_order_id")
    private RentOrder rentOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by_id")
    private UserMaster decidedBy;

    private LocalDateTime decidedAt;

    @Column(length = 500)
    private String rejectionReason;

    @OneToMany(mappedBy = "request", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<RentOrderRequestItem> items = new ArrayList<>();

    public void addItem(RentOrderRequestItem item) {
        item.setRequest(this);
        items.add(item);
    }

    public String getRequestNo() {
        return getId() == null ? null : REQUEST_PREFIX + getId();
    }

    public BigDecimal getTotalAmount() {
        return items.stream()
                .map(RentOrderRequestItem::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
