package D.A.P.ERP.payload.response;

import java.math.BigDecimal;

/**
 * One material a SKU takes at one production stage, <strong>per single piece</strong>.
 * <p>
 * The waste on the BOM line is already in {@code unitQty}, so the screen's "Raw material
 * required" panel is this quantity times the pieces being given out and nothing further has to
 * be added. That is the same thing the save writes down, so the panel and the saved order can
 * never disagree.
 */
public record ProductionBomLineResponse(
        String material,
        String materialUid,
        /** YARN, SUB_ITEM or ACCESSORIES. */
        String materialType,
        String colour,
        String size,
        String unit,
        String stage,
        BigDecimal unitQty
) {
}
