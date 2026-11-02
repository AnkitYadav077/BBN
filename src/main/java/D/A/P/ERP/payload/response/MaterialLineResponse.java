package D.A.P.ERP.payload.response;

import java.math.BigDecimal;

/**
 * One material a SKU needs, worked out from its BOM and how many of the SKU were ordered.
 * <p>
 * {@code reqdQty} is {@code unitQty x parent qty x (1 + waste / 100)} - the amount per one of
 * whatever this line hangs off, times how many of those are needed, plus whatever is expected to
 * be lost.
 * <p>
 * Lines come back flat but describe a tree. A sub item that has a BOM of its own is followed by
 * the materials <strong>it</strong> is made of, at {@code level} one deeper, and so on down. Use
 * {@code level} to indent and {@code parent} to say what a line belongs to; a top level line has
 * {@code level} 0 and no parent.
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
        String unit,
        int level,
        String parent,
        String parentUid
) {
}
