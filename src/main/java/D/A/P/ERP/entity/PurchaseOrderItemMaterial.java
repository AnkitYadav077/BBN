package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import D.A.P.ERP.enums.MaterialType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * One raw material being sent out with a job work line: what the job worker is given to make the
 * sub item from.
 * <p>
 * Only job work lines have these. Buying a sub item ready made sends nothing, and neither yarn
 * nor accessories are made by anyone on our behalf.
 * <p>
 * Worked out when the order is cut, from the sub item's BOM as it was last approved, times how
 * many are being made - and then <strong>kept</strong>. What was promised to a job worker does
 * not change because the BOM was revised afterwards, which is the same reason the BOM and the
 * order keep approved copies of their own.
 * <p>
 * The names are copied in rather than joined to, so the order reads as it did when it was placed
 * even if a material is renamed later. {@code yarn} and {@code subItem} are kept so a row can
 * still be traced back to its master.
 */
@Entity
@Table(name = "purchase_order_item_material")
@Getter
@Setter
@NoArgsConstructor
public class PurchaseOrderItemMaterial extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_order_item_id", nullable = false)
    private PurchaseOrderItem purchaseOrderItem;

    // YARN or SUB_ITEM - a sub item's BOM can ask for either, but never an accessory
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MaterialType materialType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "yarn_id")
    private YarnMaster yarn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sub_item_id")
    private SubItemMaster subItem;

    @Column(nullable = false, length = 150)
    private String materialName;

    @Column(length = 100)
    private String colour;

    @Column(length = 50)
    private String unitName;

    @Column(length = 100)
    private String stage;

    /** How much is being sent: what one takes, times how many are being made. */
    @Column(nullable = false, precision = 18, scale = 4)
    private BigDecimal qty;

    // keeps the materials in the order the sub item's BOM lists them
    @Column(nullable = false)
    private int lineOrder;
}
