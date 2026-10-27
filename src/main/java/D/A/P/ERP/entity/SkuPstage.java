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
 * One production stage of one SKU, and where it falls in the run. The same stage cannot be put
 * on a SKU twice.
 * <p>
 * There is no API of its own. Stages are added and removed through the SKU Master APIs.
 */
@Entity
@Table(name = "sku_pstage",
        uniqueConstraints = @UniqueConstraint(name = "uk_sku_pstage", columnNames = {"sku_id", "pstage_id"}))
@Getter
@Setter
@NoArgsConstructor
public class SkuPstage extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sku_id", nullable = false)
    private SKUMaster sku;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pstage_id", nullable = false)
    private PStageMaster pstage;

    // 1, 2, 3 ... the order the stages run in for this SKU
    @Column(nullable = false)
    private Integer sequence;
}
