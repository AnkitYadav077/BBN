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
@Table(name = "sku_master")
@Getter
@Setter
@NoArgsConstructor
public class SKUMaster extends BaseEntity {

    @Column(nullable = false, length = 150)
    private String styleName;

    @Column(nullable = false, unique = true, length = 100)
    private String itemCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "item_type_id")
    private ItemTypeMaster itemType;

    @Column(length = 150)
    private String buyerSkuName;

    @Column(length = 100)
    private String barcodeNo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "buyer_id")
    private BuyerMaster buyer;

    // false hides the SKU from the lists people pick from, without deleting it
    @Column(nullable = false)
    private boolean status = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "size_id")
    private SizeMaster size;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "colour_id")
    private ColourMaster colour;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "loom_type_id")
    private LoomTypeMaster loomType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shape_id")
    private ShapeMaster shape;

    @Column(length = 500)
    private String composition;

    @Column(precision = 12, scale = 3)
    private BigDecimal gsm;

    // GSM of the finished goods
    @Column(precision = 12, scale = 3)
    private BigDecimal fgGsm;

    @Column(precision = 12, scale = 3)
    private BigDecimal weight;

    @Column(precision = 18, scale = 6)
    private BigDecimal blankAreaSqFt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unit_id")
    private UnitMaster unit;

    @Column(length = 20)
    private String hsnCode;

    @Column(length = 1000)
    private String description;
}
