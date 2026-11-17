package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * One SKU on a production order.
 * <p>
 * The three amounts are all given because the screen shows all three: {@code amount} is what the
 * work costs, {@code gstAmount} the tax on top, {@code totalAmount} the two together.
 */
public record ProductionOrderItemResponse(
        String uid,
        String srUid,
        String srNo,
        String buyerOrderNo,
        String skuUid,
        String itemCode,
        String itemName,
        String colour,
        String size,
        String imageUrl,
        BigDecimal qty,
        BigDecimal rate,
        BigDecimal gstPercent,
        BigDecimal amount,
        BigDecimal gstAmount,
        BigDecimal totalAmount,
        /** What went out with this line. Empty on a straight purchase, which sends nothing. */
        List<ProductionOrderItemMaterialResponse> materials
) {
}
