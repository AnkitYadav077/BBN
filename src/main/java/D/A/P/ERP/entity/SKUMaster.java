package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import org.hibernate.annotations.BatchSize;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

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

    // what kind of material this SKU is; see MaterialTypeMaster, which is a master rather than
    // the fixed MaterialType enum the BOM lines use
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "material_type_id")
    private MaterialTypeMaster materialType;

    @Column(length = 150)
    private String buyerSkuName;

    // optional, but a barcode belongs to one SKU: any number of SKUs may have none,
    // and no two may share one
    @Column(unique = true, length = 100)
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

    /**
     * The one picture of this SKU, or null when nobody has uploaded one. It belongs to the SKU:
     * deleting the SKU deletes the row, and {@link #setImage} replaces whatever was there.
     */
    @OneToOne(mappedBy = "sku", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private SkuImage image;

    /**
     * Puts the image on the SKU, dropping the one already there. The old row is deleted because
     * the link uses orphanRemoval; its file is deleted by the service.
     */
    public void setImage(SkuImage newImage) {
        if (image != null) {
            image.setSku(null);
        }
        if (newImage != null) {
            newImage.setSku(this);
        }
        image = newImage;
    }

    /**
     * The production stages this SKU runs through, in order. They belong to it: deleting the SKU
     * deletes them, and a stage dropped from this list is deleted too.
     */
    @OneToMany(mappedBy = "sku", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sequence, id")
    @BatchSize(size = 50)
    private List<SkuPstage> pstages = new ArrayList<>();

    public void addPstage(SkuPstage stage) {
        stage.setSku(this);
        pstages.add(stage);
        sortPstages();
    }

    /**
     * Puts the list back in sequence order. The database does this on every load because of the
     * OrderBy, but a list changed in memory has to be told.
     */
    public void sortPstages() {
        pstages.sort(Comparator.comparing(SkuPstage::getSequence,
                Comparator.nullsLast(Comparator.naturalOrder())));
    }

    /**
     * Drops the stage from the list, which deletes its row because the list uses orphanRemoval.
     */
    public void removePstage(SkuPstage stage) {
        pstages.remove(stage);
        stage.setSku(null);
    }
}
