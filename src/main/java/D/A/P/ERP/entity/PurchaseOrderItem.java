package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import D.A.P.ERP.enums.MaterialType;
import D.A.P.ERP.enums.SubItemType;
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
 * One material on a purchase order: how much of it is being bought, at what rate.
 * <p>
 * The material is held as a type and a link to the master it belongs to, with exactly one of the
 * three links set. Only yarn can be ordered today; the other two are here so sub items and
 * accessories need no change to the table when their turn comes.
 * <p>
 * <strong>Colour and unit are stored as text, not as links.</strong> That is deliberate and it
 * is what makes the balance correct. A requirement row is one material, in one colour, in one
 * unit, and the approved copy of a BOM spells those out as text - so matching an order line back
 * to the requirement it fills has to compare the same text. Were the colour held as a link,
 * renaming a colour would quietly stop the two matching, the order would drop out of the
 * ordered total, and the same quantity could be bought twice.
 *
 * @see BomApprovedLine the approved copy these names are matched against
 */
@Entity
@Table(name = "purchase_order_item")
@Getter
@Setter
@NoArgsConstructor
public class PurchaseOrderItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_order_id", nullable = false)
    private PurchaseOrder purchaseOrder;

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

    // part of what identifies the requirement being filled; see the note on this class
    @Column(length = 100)
    private String colour;

    @Column(length = 50)
    private String unitName;

    // the stage the material is wanted for
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pstage_id")
    private PStageMaster pstage;

    /**
     * For a sub item, whether this order is buying it ready made or sending the work out.
     * <p>
     * It belongs to the order rather than to the sub item master because it is a decision taken
     * each time something is bought: the same sub item can be job worked on one order and bought
     * on the next, depending on who has capacity and what it costs that week.
     * <p>
     * Null on a yarn or accessory line, where the question does not arise.
     */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private SubItemType subItemType;

    /** How much is being bought on this order. Never more than the requirement has left. */
    @Column(nullable = false, precision = 18, scale = 4)
    private BigDecimal qty;

    @Column(precision = 18, scale = 4)
    private BigDecimal rate;

    @Column(precision = 6, scale = 2)
    private BigDecimal gstPercent;

    /**
     * The uid of whichever master this line points at, for matching against a requirement row.
     */
    public String materialUid() {
        return switch (materialType) {
            case YARN -> yarn == null ? null : yarn.getUid();
            case SUB_ITEM -> subItem == null ? null : subItem.getUid();
            case ACCESSORIES -> accessories == null ? null : accessories.getUid();
        };
    }

    /**
     * The name of whichever master this line points at.
     */
    public String materialName() {
        return switch (materialType) {
            case YARN -> yarn == null ? null : yarn.getYarnName();
            case SUB_ITEM -> subItem == null ? null : subItem.getItemName();
            case ACCESSORIES -> accessories == null ? null : accessories.getAccessoriesName();
        };
    }
}
