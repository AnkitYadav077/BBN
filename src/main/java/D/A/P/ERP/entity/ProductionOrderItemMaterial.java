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
 * One raw material going out with a production order line: what the vendor is given to do the
 * stage with.
 * <p>
 * Worked out when the order is cut, from the SKU's BOM as it was last approved - only the lines
 * standing at this order's stage - times how many pieces are being given out, and then
 * <strong>kept</strong>. What was handed to a vendor does not change because the BOM was revised
 * afterwards, which is the same reason the BOM and the SR order keep approved copies of their
 * own.
 * <p>
 * All three material kinds can appear, unlike on a purchase order line, where only a sub item's
 * own BOM was ever opened. A SKU's BOM can ask for yarn, sub items and accessories at the same
 * stage, and all three leave the stores together.
 * <p>
 * The names are copied in rather than joined to, so the order reads as it did when it was placed
 * even if a material is renamed later. The three links are kept so a row can still be traced
 * back to its master.
 *
 * @see PurchaseOrderItemMaterial the same idea on the material-buying side
 */
@Entity
@Table(name = "production_order_item_material")
@Getter
@Setter
@NoArgsConstructor
public class ProductionOrderItemMaterial extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "production_order_item_id", nullable = false)
    private ProductionOrderItem productionOrderItem;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MaterialType materialType;

    // exactly one of the three is set, the one the materialType names
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "yarn_id")
    private YarnMaster yarn;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sub_item_id")
    private SubItemMaster subItem;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "accessories_id")
    private AccessoriesMaster accessories;

    @Column(nullable = false, length = 150)
    private String materialName;

    @Column(length = 100)
    private String colour;

    @Column(length = 150)
    private String size;

    @Column(length = 50)
    private String unitName;

    /**
     * The stage the BOM line stood at. It is the order's stage on every row, copied here so the
     * row reads on its own, the same way the rest of the names are.
     */
    @Column(length = 100)
    private String stage;

    /** How much is being sent: what one piece takes, times how many pieces. */
    @Column(nullable = false, precision = 18, scale = 4)
    private BigDecimal qty;

    // keeps the materials in the order the SKU's BOM lists them
    @Column(nullable = false)
    private int lineOrder;

    /** The uid of whichever master this row points at. */
    public String materialUid() {
        return switch (materialType) {
            case YARN -> yarn == null ? null : yarn.getUid();
            case SUB_ITEM -> subItem == null ? null : subItem.getUid();
            case ACCESSORIES -> accessories == null ? null : accessories.getUid();
        };
    }
}
