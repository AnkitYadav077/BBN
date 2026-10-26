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
 * A size is described by its unit and its measurements. The name and the two areas are worked
 * out by the service from those, never sent in: see SizeMasterService.
 */
@Entity
@Table(name = "size_master")
@Getter
@Setter
@NoArgsConstructor
public class SizeMaster extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "unit_id", nullable = false)
    private UnitMaster unit;

    @Column(precision = 12, scale = 3)
    private BigDecimal length;

    @Column(precision = 12, scale = 3)
    private BigDecimal width;

    @Column(precision = 12, scale = 3)
    private BigDecimal height;

    @Column(nullable = false)
    private boolean roundShape;

    @Column(precision = 6, scale = 2)
    private BigDecimal shrinkPercent;

    // built from the unit and the measurements, e.g. "120 x 180 CM"
    @Column(nullable = false, length = 150)
    private String sizeName;

    // empty when the unit has no metersPerUnit, because then the area cannot be worked out
    @Column(precision = 18, scale = 6)
    private BigDecimal sqMeter;

    @Column(precision = 18, scale = 6)
    private BigDecimal sqFt;
}
