package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * One SKU on the order with everything it needs.
 * <p>
 * {@code materials} is empty when the SKU has no BOM to work from, which is the signal that one
 * has to be made before the order can be costed.
 */
public record MaterialRequirementSkuResponse(
        String itemUid,
        String sku,
        String skuUid,
        String styleName,
        String colour,
        String size,
        String imagePath,
        String imageUrl,
        BigDecimal orderQty,
        String bomType,
        List<MaterialLineResponse> materials
) {
}
