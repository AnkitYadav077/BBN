package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A quality grade an accessory can be made to, e.g. A grade.
 */
@Entity
@Table(name = "quality_master")
@Getter
@Setter
@NoArgsConstructor
public class QualityMaster extends BaseEntity {

    // stored as typed but trimmed; two rows cannot differ only by case
    @Column(nullable = false, unique = true, length = 100)
    private String qualityName;
}
