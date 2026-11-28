package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "item_type_master")
@Getter
@Setter
@NoArgsConstructor
public class ItemTypeMaster extends BaseEntity {

    // stored trimmed, e.g. "Finished Goods"; two item types cannot differ only by case
    @Column(nullable = false, unique = true, length = 100)
    private String itemTypeName;
}
