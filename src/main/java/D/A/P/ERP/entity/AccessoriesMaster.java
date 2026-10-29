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
 * One accessory in one size and quality. Quality is typed in; it has no master of its own.
 * <p>
 * The whole combination is unique, not the name on its own, so the same name can be used again
 * as long as something else about the row differs.
 */
@Entity
@Table(name = "accessories_master",
        uniqueConstraints = @UniqueConstraint(name = "uk_accessories_master",
                columnNames = {"accessories_name", "size_id", "quality"}))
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

    // typed in, trimmed
    @Column(nullable = false, length = 100)
    private String quality;
}
