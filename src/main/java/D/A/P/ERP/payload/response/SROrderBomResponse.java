package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * One line of an SR order together with the BOM it is made to.
 * <p>
 * Three things can be true of a line, and the response says which:
 * <ul>
 *   <li>a BOM was chosen - {@code bomType} names it and {@code bom} holds it;</li>
 *   <li>the SKU has BOMs but none was chosen - {@code bom} is null and {@code availableTypes}
 *       lists what there is to choose from;</li>
 *   <li>the SKU has no BOM at all - {@code bom} is null and {@code availableTypes} is empty.</li>
 * </ul>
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
        BomResponse bom,
        List<String> availableTypes
) {
}
