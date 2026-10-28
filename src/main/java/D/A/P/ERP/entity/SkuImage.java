package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The one picture of one SKU. The file itself lives on disk - locally under the "SKU Image"
 * folder, on Railway under the mounted volume - and this row remembers where it went and what
 * it was before it was converted.
 * <p>
 * Whatever is uploaded (JPG, JPEG, PNG, ...) is converted to WebP, so the original format and
 * the converted format are both kept, along with both file sizes, to show how much was saved.
 * <p>
 * A SKU has at most one image: the {@code sku_id} column is unique, so a second upload replaces
 * the first rather than adding to it.
 */
@Entity
@Table(name = "sku_image")
@Getter
@Setter
@NoArgsConstructor
public class SkuImage extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sku_id", nullable = false, unique = true)
    private SKUMaster sku;

    // the name the file was uploaded under, e.g. rugs.jpg
    @Column(nullable = false, length = 255)
    private String originalFileName;

    // jpg, jpeg, png ... taken from the uploaded name
    @Column(nullable = false, length = 20)
    private String originalFormat;

    // the name it was stored under, e.g. rugs.webp
    @Column(nullable = false, length = 255)
    private String convertedFileName;

    @Column(nullable = false, length = 20)
    private String convertedFormat;

    // relative to the storage folder, so moving the folder does not invalidate the rows
    @Column(nullable = false, length = 500)
    private String imagePath;

    @Column(nullable = false)
    private Long originalSizeBytes;

    @Column(nullable = false)
    private Long convertedSizeBytes;
}
