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
 * A size is described by its unit and its measurements. Every field here is entered by hand,
 * including the name and the two areas - nothing is worked out from anything else.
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

    // entered, e.g. "120 x 180 CM"; two rows cannot differ only by case
    @Column(nullable = false, unique = true, length = 150)
    private String sizeName;

    @Column(precision = 18, scale = 6)
    private BigDecimal sqMeter;

    @Column(precision = 18, scale = 6)
    private BigDecimal sqFt;
}
