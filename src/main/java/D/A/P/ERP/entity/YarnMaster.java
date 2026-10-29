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
 * One yarn in one colour. The same yarn in another colour is a row of its own.
 * <p>
 * The name and its links together are unique, not the name on its own, so the same name can be
 * used again as long as something else about the row differs. The status is left out of that:
 * switching a row off does not free its name.
 */
@Entity
@Table(name = "yarn_master",
        uniqueConstraints = @UniqueConstraint(name = "uk_yarn_master",
                columnNames = {"yarn_name", "colour_id", "unit_id", "yarn_group_id"}))
@Getter
@Setter
@NoArgsConstructor
public class YarnMaster extends BaseEntity {

    // stored as typed but trimmed
    @Column(nullable = false, length = 150)
    private String yarnName;

    // optional, but a code belongs to one row: any number may have none, and no two may share one
    @Column(unique = true, length = 50)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "colour_id", nullable = false)
    private ColourMaster colour;

    // optional: a row does not have to name one
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unit_id")
    private UnitMaster unit;

    // optional: a row does not have to name one
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "yarn_group_id")
    private YarnGroupMaster yarnGroup;

    // false hides the row from the lists people pick from, without deleting it
    @Column(nullable = false)
    private boolean status = true;
}
