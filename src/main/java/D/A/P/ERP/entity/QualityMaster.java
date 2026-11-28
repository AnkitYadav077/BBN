package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "quality_master")
@Getter
@Setter
@NoArgsConstructor
public class QualityMaster extends BaseEntity {

    // stored trimmed, e.g. "Premium"; two qualities cannot differ only by case
    @Column(nullable = false, unique = true, length = 100)
    private String qualityName;

    // switched off rather than deleted once it is in use
    @Column(nullable = false)
    private boolean status = true;
}
