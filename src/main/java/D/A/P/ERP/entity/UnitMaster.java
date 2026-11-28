package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "unit_master")
@Getter
@Setter
@NoArgsConstructor
public class UnitMaster extends BaseEntity {

    // stored trimmed, e.g. "Kilogram"; two units cannot differ only by case
    @Column(nullable = false, unique = true, length = 50)
    private String unitName;

    // the short form shown next to a quantity, stored upper case, e.g. "KG"
    @Column(nullable = false, unique = true, length = 20)
    private String code;

    // switched off rather than deleted once it is in use
    @Column(nullable = false)
    private boolean status = true;
}
