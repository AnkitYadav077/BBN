package D.A.P.ERP.payload.response;

import java.math.BigDecimal;

/**
 * One raw material going out with a job work line, as it was worked out when the order was cut.
 * <p>
 * {@code forMaterial} is the sub item it is going out to make, which is what the screen's "For"
 * column shows.
 */
public record PurchaseOrderItemMaterialResponse(
        String uid,
        String material,
        String materialUid,
        String materialType,
        String colour,
        String unit,
        String stage,
        String forMaterial,
        BigDecimal qty
) {
}
