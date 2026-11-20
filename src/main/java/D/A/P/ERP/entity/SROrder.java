package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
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

import org.hibernate.annotations.BatchSize;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sr_order")
@Getter
@Setter
@NoArgsConstructor
public class SROrder extends BaseEntity {

    /** Put in front of the internal order number in responses, so ION 1 is shown as SR-1. */
    public static final String ION_PREFIX = "SR-";

    /**
     * Internal order number: 1, 2, 3 ... handed out by the service, separate from the database id
     * so it can be renumbered later without touching the primary key.
     */
    @Column(nullable = false, unique = true)
    private Long ion;

    /**
     * Whether the order is approved <strong>as it stands</strong>. A new order starts unapproved.
     * An admin or super admin approves it, and an edit that changes what the order needs buying
     * sets it back: see SROrderService#approve.
     */
    @Column(name = "is_approve", nullable = false)
    private boolean approved;

    /**
     * Whether this order came from a mail an admin approved, rather than somebody typing it in.
     * <p>
     * It is written once, by the mail approval itself, and never again - there is no way to set
     * it through the API, so an order cannot claim an origin it does not have. The mail it came
     * from is still found the other way round, through {@code mail_order.sr_order_id}; this says
     * only that there was one, which is the question a list of orders needs answered without
     * reading a second table.
     */
    @Column(name = "is_by_mail", nullable = false)
    private boolean byMail;

    /**
     * Whether the order has <strong>ever</strong> been approved.
     * <p>
     * Not the same question as {@link #approved}, and material requirements ask this one. An
     * order edited after approval is no longer approved but has a last approved state to show,
     * so it stays on the requirements list with those figures until the edit is signed off. One
     * that has never been approved has nothing to show and never appears.
     * <p>
     * Once true it stays true.
     */
    @Column(nullable = false)
    private boolean everApproved;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "buyer_id", nullable = false)
    private BuyerMaster buyer;

    // the buyer's own PO number
    @Column(nullable = false, length = 100)
    private String buyerOrderNo;

    private LocalDate orderDate;

    @Column(nullable = false)
    private LocalDate deliveryBy;

    private LocalDate exFactory;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "merchandiser_id")
    private UserMaster merchandiser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "marketing_head_id")
    private UserMaster marketingHead;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_head_id")
    private UserMaster productHead;

    /**
     * The lines of this order. They belong to it: saving the order saves them, deleting the order
     * deletes them, and a line dropped from this list is deleted too.
     */
    @OneToMany(mappedBy = "srOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    @BatchSize(size = 50)
    private List<OrderedItem> items = new ArrayList<>();

    /**
     * The lines as they stood when the order was last approved. Material requirements read these
     * rather than the live lines, so an edit cannot change what is being bought until it has been
     * approved. Rebuilt from scratch on every approval.
     */
    @OneToMany(mappedBy = "srOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lineOrder, id")
    @BatchSize(size = 50)
    private List<SROrderApprovedItem> approvedItems = new ArrayList<>();

    /**
     * Throws away what was approved and copies the live lines in their place.
     */
    public void replaceApprovedItems(List<SROrderApprovedItem> lines) {
        approvedItems.forEach(line -> line.setSrOrder(null));
        approvedItems.clear();
        lines.forEach(line -> {
            line.setSrOrder(this);
            approvedItems.add(line);
        });
    }

    public void addItem(OrderedItem item) {
        item.setSrOrder(this);
        items.add(item);
    }

    /**
     * Drops the line from the list, which deletes its row because the list uses orphanRemoval.
     */
    public void removeItem(OrderedItem item) {
        items.remove(item);
        item.setSrOrder(null);
    }
}
