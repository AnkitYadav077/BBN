package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "unit_master")
@Getter
@Setter
@NoArgsConstructor
public class UnitMaster extends BaseEntity {

    // stored as typed but trimmed, e.g. CM; two units cannot differ only by case
    @Column(nullable = false, unique = true, length = 50)
    private String unitName;

    /**
     * How many metres one of this unit is, e.g. 0.01 for CM. Size Master needs it to work out
     * the area in square metres and square feet; a unit without it leaves those areas empty.
     */
    @Column(precision = 18, scale = 9)
    private BigDecimal metersPerUnit;
}
