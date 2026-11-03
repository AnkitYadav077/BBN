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

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * An order placed on one vendor for material an SR order needs.
 * <p>
 * A purchase order is cut <strong>against</strong> an SR order, from what its approved bills of
 * material work out to. It never covers the whole requirement by itself: the same requirement
 * can be split across several vendors, and part of it can be left for later, so one SR order
 * usually has several of these hanging off it.
 * <p>
 * What is <em>not</em> here is as important as what is. The required, ordered and balance
 * quantities are worked out fresh every time they are asked for - required from the approved
 * BOMs, ordered by adding up the lines of every purchase order already cut. Storing them would
 * mean two sources for one number, and the stored one going stale the moment a BOM is approved.
 */
@Entity
@Table(name = "purchase_order")
@Getter
@Setter
@NoArgsConstructor
public class PurchaseOrder extends BaseEntity {

    /**
     * The purchase order number, generated here and never repeated - {@code PO/2627/000001}.
     * <p>
     * The middle is the financial year the order falls in, taken from its PO date, and the last
     * part counts within that year from one. The counter starts again each April, which is why
     * the year has to be part of the number for it to stay unique.
     * <p>
     * The unique index is what guarantees it. Two orders created in the same instant would work
     * out the same next number, and the second insert fails rather than quietly repeating it.
     */
    @Column(nullable = false, unique = true, length = 32)
    private String poNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sr_order_id", nullable = false)
    private SROrder srOrder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vendor_id", nullable = false)
    private VendorMaster vendor;

    @Column
    private LocalDate poDate;

    @Column
    private LocalDate deliveryStartDate;

    @Column
    private LocalDate deliveryEndDate;

    // who in the office is placing it
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "purchase_concern_id")
    private UserMaster purchaseConcern;

    // which of our units the goods are delivered to
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "deliver_to_id")
    private PlantUnitMaster deliverTo;

    @Column(length = 500)
    private String remarks;

    /**
     * A new purchase order starts unapproved. An admin or super admin approves it.
     * <p>
     * It counts against the balance either way: a quantity someone has already committed to a
     * vendor is not available to commit again, approved or not. Deleting the order is what gives
     * it back.
     */
    @Column(name = "is_approve", nullable = false)
    private boolean approved;

    /**
     * The lines. They belong to the order: saving it saves them, deleting it deletes them, and a
     * line dropped from the list is deleted too.
     */
    @OneToMany(mappedBy = "purchaseOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    @BatchSize(size = 50)
    private List<PurchaseOrderItem> items = new ArrayList<>();

    public void addItem(PurchaseOrderItem item) {
        item.setPurchaseOrder(this);
        items.add(item);
    }

    public void removeItem(PurchaseOrderItem item) {
        items.remove(item);
        item.setPurchaseOrder(null);
    }
}
