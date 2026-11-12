package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import D.A.P.ERP.enums.MaterialType;
import D.A.P.ERP.enums.SubItemType;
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

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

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

    /**
     * Which SR order this line is buying for.
     * <p>
     * It is on the line rather than on the order because one save is one purchase order number,
     * and a save can cover several SR orders at once - the screen lets a buyer work through
     * SR-1, SR-2 and SR-3 and then save the lot. Every line still names exactly one SR order, so
     * the balance it comes off is never in doubt.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sr_order_id", nullable = false)
    private SROrder srOrder;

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
     * For a sub item, whether this order buys it ready made or sends the work out.
     * <p>
     * Null on a yarn or accessory line, where the question does not arise.
     */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private SubItemType subItemType;

    /**
     * The raw material going out with a job work line, worked out when the order was cut and
     * kept as it was. Empty on every other kind of line.
     */
    @OneToMany(mappedBy = "purchaseOrderItem", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lineOrder, id")
    @BatchSize(size = 50)
    private List<PurchaseOrderItemMaterial> materials = new ArrayList<>();

    public void addMaterial(PurchaseOrderItemMaterial material) {
        material.setPurchaseOrderItem(this);
        materials.add(material);
    }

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
