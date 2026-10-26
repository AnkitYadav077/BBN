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

@Entity
@Table(name = "department_master")
@Getter
@Setter
@NoArgsConstructor
public class DepartmentMaster extends BaseEntity {

    // stored as typed but trimmed, e.g. "Cutting"; two departments cannot differ only by case
    @Column(nullable = false, unique = true, length = 100)
    private String departmentName;

    // the factory unit this department sits in
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plant_unit_id")
    private PlantUnitMaster plantUnit;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "head_id")
    private UserMaster head;
}
