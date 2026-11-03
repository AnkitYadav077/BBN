package D.A.P.ERP.payload.response;

import java.math.BigDecimal;

/**
 * One material an order needs, beside one purchase order that has been cut for it.
 * <p>
 * There is a row per purchase order, not per material: 180 Kg bought from four vendors is four
 * rows, each naming its own order and what was bought on it, and all four repeating the material
 * and the quantity required. A material nothing has been ordered for yet gets one row with no
 * order on it.
 * <p>
 * {@code orderBalance} is what is left to order of the material as a whole, so it reads the same
 * on each of its rows - it answers "how much more to buy", not "how much after this one".
 */
public record MaterialStatusResponse(
        String material,
        String materialUid,
        String materialType,
        String colour,
        String unit,
        BigDecimal reqdQty,
        String poNo,
        String vendor,
        String vendorUid,
        boolean poApproved,
        BigDecimal orderQty,
        BigDecimal orderBalance
) {
}
