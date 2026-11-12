package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * One line of a purchase order.
 * <p>
 * The three amounts are all given because a purchase screen shows all three: {@code amount} is
 * what the goods cost, {@code gstAmount} the tax on top, {@code totalAmount} the two together.
 */
public record PurchaseOrderItemResponse(
        String uid,
        String srUid,
        String srNo,
        String buyerOrderNo,
        String material,
        String materialUid,
        String materialType,
        String colour,
        String unit,
        String pstage,
        String pstageUid,
        String subItemType,
        BigDecimal qty,
        BigDecimal rate,
        BigDecimal gstPercent,
        BigDecimal amount,
        BigDecimal gstAmount,
        BigDecimal totalAmount,
        List<PurchaseOrderItemMaterialResponse> materials
) {
}
