package D.A.P.ERP.payload.response;

import java.time.LocalDate;
import java.util.List;

/**
 * What one SR order still needs buying of one kind of material, ready to cut a purchase order
 * from.
 */
public record PoRequirementResponse(
        String srUid,
        String srNo,
        String poNo,
        LocalDate orderDate,
        LocalDate exFactory,
        LocalDate deliveryBy,
        String buyerCode,
        String buyer,
        String materialType,
        List<PoRequirementLineResponse> items
) {
}
