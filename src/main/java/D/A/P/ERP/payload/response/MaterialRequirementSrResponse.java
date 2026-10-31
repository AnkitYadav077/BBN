package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One SR order in the list people pick from before looking at its material requirements.
 */
public record MaterialRequirementSrResponse(
        String srUid,
        String srNo,
        LocalDate orderDate,
        String buyerOrderNo,
        String buyerCode,
        String buyer,
        int styles,
        BigDecimal orderQty
) {
}
