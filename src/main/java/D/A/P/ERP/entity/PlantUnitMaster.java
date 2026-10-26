package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A factory or plant unit, e.g. Unit 1 or Head Office. Not to be confused with
 * {@link UnitMaster}, which is a unit of measurement such as CM.
 */
@Entity
@Table(name = "plant_unit_master")
@Getter
@Setter
@NoArgsConstructor
public class PlantUnitMaster extends BaseEntity {

    // stored as typed but trimmed; two units cannot differ only by case
    @Column(nullable = false, unique = true, length = 100)
    private String plantUnitName;
}
