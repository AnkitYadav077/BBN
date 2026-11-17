package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * What one SR order has left to make: every SKU on it, every stage each SKU goes through, and
 * what each stage takes.
 * <p>
 * This is the production screen's second call, made once an SR order is picked. It carries every
 * stage rather than only the one selected, so changing the stage dropdown needs no further call;
 * pass {@code pstageUid} to narrow it to one when that is all that is wanted.
 */
public record ProductionPlanResponse(
        String srUid,
        String srNo,
        String buyerOrderNo,
        String buyerUid,
        String buyerCode,
        String buyerName,
        LocalDate orderDate,
        LocalDate exFactory,
        LocalDate deliveryBy,
        int styles,
        BigDecimal orderQty,
        List<ProductionPlanSkuResponse> skus
) {
}
