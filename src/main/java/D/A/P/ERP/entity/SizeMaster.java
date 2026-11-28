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

@Entity
@Table(name = "size_master")
@Getter
@Setter
@NoArgsConstructor
public class SizeMaster extends BaseEntity {

    // the dimensions, all in the one unit below; any of them can be left out, e.g. a flat item
    // has no height
    @Column(precision = 12, scale = 3)
    private BigDecimal length;

    @Column(precision = 12, scale = 3)
    private BigDecimal width;

    @Column(precision = 12, scale = 3)
    private BigDecimal height;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unit_id")
    private UnitMaster unit;

    // stored trimmed, e.g. "4x6 ft"; two sizes cannot differ only by case
    @Column(nullable = false, unique = true, length = 100)
    private String sizeName;

    // switched off rather than deleted once it is in use
    @Column(nullable = false)
    private boolean status = true;
}
