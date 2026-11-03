package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Everything one SR order needs making: the order's own details, each SKU with its materials,
 * and the same materials added up across the whole order.
 */
public record MaterialRequirementResponse(
        String srUid,
        String srNo,
        LocalDate orderDate,
        String buyerOrderNo,
        String buyerCode,
        String buyer,
        int styles,
        BigDecimal orderQty,
        List<MaterialRequirementSkuResponse> skus,
        List<MaterialTotalResponse> totals,
        List<MaterialStatusResponse> materialStatus
) {
}
