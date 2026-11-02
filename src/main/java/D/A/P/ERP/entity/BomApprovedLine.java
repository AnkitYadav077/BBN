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
 * One line of a BOM as it stood when it was last approved.
 * <p>
 * This is a copy, not a link. Material requirements are worked out from these rows rather than
 * from the live lines, so editing a BOM cannot change what a placed order needs until an admin
 * has approved the edit. Approving rebuilds the whole set from the live lines.
 * <p>
 * The names are copied in rather than joined to, for two reasons: the report then needs no joins
 * at all, and a material renamed after approval still reads here as it did when it was approved,
 * which is what was actually signed off. {@code materialUid} is kept so the row can still be
 * traced back to its master.
 * <p>
 * There is no API of its own. These rows appear and disappear as BOMs are approved.
 */
@Entity
@Table(name = "bom_approved_line")
@Getter
@Setter
@NoArgsConstructor
public class BomApprovedLine extends BaseEntity implements ApprovedBomLine {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bom_id", nullable = false)
    private Bom bom;

    // YARN, SUB_ITEM or ACCESSORIES - which master materialUid belongs to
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

    // keeps the yarns, then sub items, then accessories in the order the BOM lists them
    @Column(nullable = false)
    private int lineOrder;
}
