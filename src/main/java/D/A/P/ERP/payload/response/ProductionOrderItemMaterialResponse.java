package D.A.P.ERP.payload.response;

import java.math.BigDecimal;

/**
 * One raw material that went out with a production order line, as it was worked out when the
 * order was cut.
 * <p>
 * {@code forSku} is the SKU it was sent to make, which is what the screen's "For" column shows.
 */
public record ProductionOrderItemMaterialResponse(
        String uid,
        String material,
        String materialUid,
        String materialType,
        String colour,
        String size,
        String unit,
        String stage,
        String forSku,
        BigDecimal qty
) {
}
