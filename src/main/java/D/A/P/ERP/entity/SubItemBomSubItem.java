package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * One sub item line of a sub item's BOM: a smaller sub item that goes into making this one.
 * <p>
 * This is what makes the BOM a tree rather than a list. The sub item named here may have a BOM of
 * its own, and that one may name another again, so material requirements keep walking down until
 * they reach something with no BOM to open.
 * <p>
 * {@code bom} is the BOM this line belongs to; {@code subItem} is the sub item it asks for. They
 * can never be the same sub item, directly or round a longer loop - {@code SubItemBomService}
 * refuses that, or the walk would never end.
 *
 * @see BomSubItem
 */
@Entity
@Table(name = "sub_item_bom_sub_item")
@Getter
@Setter
@NoArgsConstructor
public class SubItemBomSubItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sub_item_bom_id", nullable = false)
    private SubItemBom bom;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sub_item_id", nullable = false)
    private SubItemMaster subItem;

    @Column(nullable = false, precision = 18, scale = 4)
    private BigDecimal qty;

    /**
     * How much of this material is expected to be lost making the sub item, as a percentage. The
     * requirement is the quantity plus this, so 5 on a line of 1 per piece means 1.05 per piece.
     * Null counts as none.
     */
    @Column(precision = 6, scale = 2)
    private BigDecimal waste;

    // optional: a row does not have to name one
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unit_id")
    private UnitMaster unit;

    // optional: the stage this sub item is consumed at
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pstage_id")
    private PStageMaster pstage;
}
