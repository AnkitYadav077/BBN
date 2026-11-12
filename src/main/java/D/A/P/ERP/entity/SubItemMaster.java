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
 * One sub item: what it is, in which colour and size, and which material type it belongs to.
 * <p>
 * The name and its links together are unique, not the name on its own, so the same name can be
 * used again as long as something else about the row differs. The status is left out of that:
 * switching a row off does not free its name.
 */
@Entity
@Table(name = "sub_item_master",
        uniqueConstraints = @UniqueConstraint(name = "uk_sub_item_master",
                columnNames = {"item_name", "colour_id", "size_id", "material_type_id", "unit_id"}))
@Getter
@Setter
@NoArgsConstructor
public class SubItemMaster extends BaseEntity {

    // stored as typed but trimmed
    @Column(nullable = false, length = 150)
    private String itemName;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "colour_id", nullable = false)
    private ColourMaster colour;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "size_id", nullable = false)
    private SizeMaster size;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "material_type_id", nullable = false)
    private MaterialTypeMaster materialType;

    // optional: a row does not have to name one
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unit_id")
    private UnitMaster unit;

    // false hides the row from the lists people pick from, without deleting it
    @Column(nullable = false)
    private boolean status = true;
}
