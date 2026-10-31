package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * One line of an SR order together with the BOM it is made to.
 * <p>
 * {@code bomType} and {@code bom} are the BOM the line is on - the one that was chosen, or the
 * SKU's most recent one, which a new line falls back on. Both are null only when the SKU has no
 * BOM at all, which is the signal that one has to be made.
 * <p>
 * The BOM is shown <strong>as it was last approved</strong>, the same figures the material
 * requirements are worked out from, so the two screens never disagree. Its {@code status} says
 * whether a change is waiting for approval.
 * <p>
 * {@code availableTypes} lists every type the SKU has, whether or not one is already on the
 * line, so the choice can always be offered and changed.
 */
public record SROrderBomResponse(
        String itemUid,
        String sku,
        String skuUid,
        String styleName,
        String imagePath,
        String imageUrl,
        BigDecimal qty,
        String bomType,
        ApprovedBomResponse bom,
        List<String> availableTypes
) {
}
