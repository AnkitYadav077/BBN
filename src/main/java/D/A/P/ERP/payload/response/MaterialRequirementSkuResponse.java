package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * One SKU on the order with everything it needs.
 * <p>
 * {@code materials} is what the BOM said when it was last approved, not what it says now. When
 * {@code bomApproved} is false someone is part way through changing it, and the numbers here are
 * still the ones that were signed off - the new ones appear once an admin approves them.
 * <p>
 * {@code materials} is empty when the SKU has no BOM at all, or has one that has never been
 * approved. Either way it is the signal that something has to happen before the order can be
 * costed.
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
        boolean bomApproved,
        List<MaterialLineResponse> materials
) {
}
