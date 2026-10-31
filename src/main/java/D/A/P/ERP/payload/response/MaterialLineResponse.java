package D.A.P.ERP.payload.response;

import java.math.BigDecimal;

/**
 * One material a SKU needs, worked out from its BOM and how many of the SKU were ordered.
 * <p>
 * {@code reqdQty} is {@code unitQty x order qty x (1 + waste / 100)} - the amount per piece,
 * times the pieces, plus whatever is expected to be lost.
 */
public record MaterialLineResponse(
        String material,
        String materialUid,
        String materialType,
        String colour,
        String size,
        String stage,
        boolean dyed,
        BigDecimal unitQty,
        BigDecimal waste,
        BigDecimal reqdQty,
        String unit
) {
}
