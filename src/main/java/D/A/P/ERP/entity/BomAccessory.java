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
 * One accessory on a bill of material: which accessory, how much of it, and at which production
 * stage it is used.
 * <p>
 * The same accessory may appear more than once on one BOM, because it can be used at more than
 * one stage.
 * <p>
 * There is no API of its own. Lines are added, changed and removed through the BOM APIs.
 */
@Entity
@Table(name = "bom_accessory")
@Getter
@Setter
@NoArgsConstructor
public class BomAccessory extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bom_id", nullable = false)
    private Bom bom;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "accessories_id", nullable = false)
    private AccessoriesMaster accessories;

    @Column(nullable = false, precision = 18, scale = 4)
    private BigDecimal qty;

    /**
     * How much of this material is expected to be lost making the SKU, as a percentage. The
     * requirement is the quantity plus this, so 5 on a line of 1 per piece means 1.05 per piece.
     * Null counts as none.
     */
    @Column(precision = 6, scale = 2)
    private BigDecimal waste;

    // optional: a row does not have to name one
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unit_id")
    private UnitMaster unit;

    // optional: the stage this accessory is consumed at
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pstage_id")
    private PStageMaster pstage;
}
