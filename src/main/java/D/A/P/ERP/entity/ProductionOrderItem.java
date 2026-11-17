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
import java.util.ArrayList;
import java.util.List;

/**
 * One SKU on a production order: how many pieces of it are being given out at the order's stage,
 * and at what rate per piece.
 * <p>
 * The stage is not here. It is on the order, because one order is one stage - see
 * {@link ProductionOrder}. What is here is the SR order and the SKU, because one order can carry
 * several SKUs: the screen lets someone put a quantity against each of the three SKUs an SR
 * order has at the weaving stage, and save the lot as one order with one number.
 * <p>
 * Unlike a purchase order line, nothing is held as text for matching. A purchase order has to
 * match a requirement that is only identified by a material, a colour and a unit spelled out in
 * an approved copy, so those have to be compared as text. Here the balance is identified by the
 * SR order, the SKU and the stage - three rows with three ids - so the links say it exactly and
 * renaming anything changes nothing.
 */
@Entity
@Table(name = "production_order_item")
@Getter
@Setter
@NoArgsConstructor
public class ProductionOrderItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "production_order_id", nullable = false)
    private ProductionOrder productionOrder;

    /**
     * Which SR order these pieces are being made for.
     * <p>
     * It is on the line rather than on the order for the same reason it is on a purchase order
     * line: one save is one order number, and a save can in principle cover more than one SR
     * order. Every line still names exactly one, so the balance it comes off is never in doubt.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sr_order_id", nullable = false)
    private SROrder srOrder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sku_id", nullable = false)
    private SKUMaster sku;

    /**
     * How many pieces are being given out on this order. Never more than the SR order has left
     * at this stage.
     */
    @Column(nullable = false, precision = 18, scale = 4)
    private BigDecimal qty;

    /** What the vendor is paid for one piece - the work on a job work order, the whole piece on a purchase. */
    @Column(precision = 18, scale = 4)
    private BigDecimal rate;

    @Column(precision = 6, scale = 2)
    private BigDecimal gstPercent;

    /**
     * The raw material going out with this line, worked out when the order was cut and kept as
     * it was. Empty when the order is a straight purchase, which sends nothing.
     */
    @OneToMany(mappedBy = "productionOrderItem", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lineOrder, id")
    @BatchSize(size = 50)
    private List<ProductionOrderItemMaterial> materials = new ArrayList<>();

    // keeps the SKUs in the order the screen listed them
    @Column(nullable = false)
    private int lineOrder;

    public void addMaterial(ProductionOrderItemMaterial material) {
        material.setProductionOrderItem(this);
        materials.add(material);
    }
}
