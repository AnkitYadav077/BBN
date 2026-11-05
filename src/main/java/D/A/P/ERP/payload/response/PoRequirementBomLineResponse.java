package D.A.P.ERP.payload.response;

import java.math.BigDecimal;

/**
 * One material a sub item is made of, from the sub item's own BOM as it was last approved.
 * <p>
 * {@code perUnitQty} is for <strong>one</strong> of the sub item, waste already included.
 * Multiply it by the quantity being ordered to get what has to go out with a job work order -
 * which is what the "Raw material required" panel shows as the PO quantity is typed.
 */
public record PoRequirementBomLineResponse(
        String material,
        String materialUid,
        String materialType,
        String colour,
        String unit,
        String stage,
        BigDecimal perUnitQty
) {
}
