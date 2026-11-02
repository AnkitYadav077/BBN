package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.ApprovedBomLine;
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
 * One line of a sub item's BOM as it stood when that BOM was last approved.
 * <p>
 * The same copy-not-link arrangement as {@link BomApprovedLine}, for the same reason: material
 * requirements are worked out from these rows rather than from the live lines, so editing a sub
 * item's BOM cannot change what a placed order needs until an admin has approved the edit.
 * Approving rebuilds the whole set from the live lines.
 * <p>
 * There is no API of its own. These rows appear and disappear as sub item BOMs are approved.
 */
@Entity
@Table(name = "sub_item_bom_approved_line")
@Getter
@Setter
@NoArgsConstructor
public class SubItemBomApprovedLine extends BaseEntity implements ApprovedBomLine {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sub_item_bom_id", nullable = false)
    private SubItemBom bom;

    // YARN or SUB_ITEM - which master materialUid belongs to. A sub item has no accessories.
    @Column(nullable = false, length = 20)
    private String materialType;

    @Column(nullable = false, length = 64)
    private String materialUid;

    @Column(nullable = false, length = 150)
    private String materialName;

    @Column(length = 100)
    private String colour;

    @Column(length = 150)
    private String size;

    @Column(length = 100)
    private String stage;

    @Column(nullable = false)
    private boolean dyed;

    @Column(nullable = false, precision = 18, scale = 4)
    private BigDecimal unitQty;

    @Column(precision = 6, scale = 2)
    private BigDecimal waste;

    @Column(length = 50)
    private String unitName;

    // keeps the yarns, then the sub items, in the order the BOM lists them
    @Column(nullable = false)
    private int lineOrder;
}
