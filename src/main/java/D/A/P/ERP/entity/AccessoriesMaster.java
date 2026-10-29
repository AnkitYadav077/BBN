package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One accessory in one size, quality and unit.
 * <p>
 * The name and its links together are unique, not the name on its own, so the same name can be
 * used again as long as something else about the row differs. The status is left out of that:
 * switching a row off does not free its name.
 */
@Entity
@Table(name = "accessories_master",
        uniqueConstraints = @UniqueConstraint(name = "uk_accessories_master",
                columnNames = {"accessories_name", "size_id", "quality_id", "unit_id"}))
@Getter
@Setter
@NoArgsConstructor
public class AccessoriesMaster extends BaseEntity {

    // stored as typed but trimmed
    @Column(nullable = false, length = 150)
    private String accessoriesName;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "size_id", nullable = false)
    private SizeMaster size;

    // optional: a row does not have to name one
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quality_id")
    private QualityMaster quality;

    // optional: a row does not have to name one
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unit_id")
    private UnitMaster unit;

    // false hides the row from the lists people pick from, without deleting it
    @Column(nullable = false)
    private boolean status = true;
}
