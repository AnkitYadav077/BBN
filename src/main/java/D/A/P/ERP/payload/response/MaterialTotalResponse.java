package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * One material added up across every SKU on the order, with the SKUs that need it.
 */
public record MaterialTotalResponse(
        String material,
        String materialUid,
        String materialType,
        String colour,
        String size,
        List<String> usedIn,
        BigDecimal totalReqdQty,
        String unit
) {
}
