package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "item_master")
@Getter
@Setter
@NoArgsConstructor
public class ItemMaster extends BaseEntity {

    // stored trimmed; two items cannot differ only by case
    @Column(nullable = false, unique = true, length = 150)
    private String itemName;

    // each link is chosen by uid and optional

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "item_type_id")
    private ItemTypeMaster itemType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unit_id")
    private UnitMaster unit;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "quality_id")
    private QualityMaster quality;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "size_id")
    private SizeMaster size;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "color_id")
    private ColorMaster color;

    // the price offered unless something else is agreed, per one of the unit above
    @Column(precision = 12, scale = 2)
    private BigDecimal defaultRate;

    // the weight of one of the unit above
    @Column(precision = 12, scale = 3)
    private BigDecimal unitWeight;

    // switched off rather than deleted once it is in use
    @Column(nullable = false)
    private boolean status = true;
}
