package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import D.A.P.ERP.enums.ProductionPoType;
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
import java.util.ArrayList;
import java.util.List;

/**
 * An order placed on one vendor to get <strong>one production stage</strong> of some SKUs done.
 * <p>
 * This is the other half of buying. A {@link PurchaseOrder} buys the material an SR order needs;
 * this one gives out the work that turns that material into the goods - weaving, washing,
 * finishing - a stage at a time.
 * <p>
 * Three things sit on the order rather than on its lines, because the screen has one of each and
 * every line of a save shares it: the vendor, the stage, and whether the work is job worked or
 * bought. The SR order and the SKU sit on the line, so one order can cover several SKUs - and,
 * should the screen ever allow it, several SR orders - in one save.
 * <p>
 * As on a purchase order, nothing about ordered or balance is stored. How many pieces of a SKU
 * have already been given out at a stage is worked out by adding up the lines of every
 * production order cut for it, and what is left comes off the quantity the SR order was approved
 * for. Storing either would mean two answers to one question.
 */
@Entity
@Table(name = "production_order")
@Getter
@Setter
@NoArgsConstructor
public class ProductionOrder extends BaseEntity {

    /**
     * The production order number, generated here and never repeated -
     * {@code PPO/2627/000001}.
     * <p>
     * Built the same way a purchase order number is: the middle is the financial year the order
     * falls in, the last part counts from one and never starts again. The prefix is what keeps
     * the two series apart, so {@code PPO/2627/000001} and {@code PO/2627/000001} are different
     * orders and neither has to know about the other.
     * <p>
     * The unique index is what guarantees it. Two orders created in the same instant would work
     * out the same next number, and the second insert fails rather than quietly repeating it.
     */
    @Column(nullable = false, unique = true, length = 32)
    private String poNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vendor_id", nullable = false)
    private VendorMaster vendor;

    /**
     * The production stage this order is for. One order is one stage: the material that goes out
     * with it is the BOM of that stage, and the balance it comes off is that stage's.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pstage_id", nullable = false)
    private PStageMaster pstage;

    /**
     * Job work, a straight purchase, or a purchase we supply material for. It decides whether
     * the lines carry raw material.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ProductionPoType type;

    @Column
    private LocalDate poDate;

    /**
     * When the vendor is to deliver the finished stage back.
     * <p>
     * One date, not a window, unlike a purchase order: material is bought against a delivery
     * period, while a stage of production is wanted by a day, and that day is what the next
     * stage waits on.
     */
    @Column
    private LocalDate deliveryDate;

    // who in the office is placing it
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "purchase_concern_id")
    private UserMaster purchaseConcern;

    // which of our units the finished work is delivered to
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "deliver_to_id")
    private PlantUnitMaster deliverTo;

    @Column(length = 500)
    private String remarks;

    /**
     * A new production order starts unapproved. An admin or super admin approves it.
     * <p>
     * It counts against the balance either way: pieces someone has already committed to a vendor
     * are not available to commit again, approved or not. Deleting the order is what gives them
     * back.
     */
    @Column(name = "is_approve", nullable = false)
    private boolean approved;

    /**
     * The lines. They belong to the order: saving it saves them, deleting it deletes them, and a
     * line dropped from the list is deleted too.
     */
    @OneToMany(mappedBy = "productionOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lineOrder, id")
    @BatchSize(size = 50)
    private List<ProductionOrderItem> items = new ArrayList<>();

    public void addItem(ProductionOrderItem item) {
        item.setProductionOrder(this);
        items.add(item);
    }

    public void removeItem(ProductionOrderItem item) {
        items.remove(item);
        item.setProductionOrder(null);
    }
}
