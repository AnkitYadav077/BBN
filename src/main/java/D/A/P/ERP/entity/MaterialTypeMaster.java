package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * What kind of material a sub item is - the classification a sub item is filed under.
 * <p>
 * Not to be confused with {@code MaterialType}, the enum of YARN, SUB_ITEM and ACCESSORIES that
 * says which master a BOM line points at. That one is fixed in code because the three kinds are
 * the three tables; this one is a master so the list can be added to without a release.
 */
@Entity
@Table(name = "material_type_master")
@Getter
@Setter
@NoArgsConstructor
public class MaterialTypeMaster extends BaseEntity {

    // stored as typed but trimmed; two rows cannot differ only by case
    @Column(nullable = false, unique = true, length = 100)
    private String materialTypeName;
}
