package D.A.P.ERP.utils;

import D.A.P.ERP.entity.Bom;
import D.A.P.ERP.entity.BomApprovedLine;
import D.A.P.ERP.payload.response.MaterialLineResponse;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Turns a BOM into the materials an order line needs.
 * <p>
 * Always reads the copy taken when the BOM was last <strong>approved</strong>, never its live
 * lines, so an edit cannot move the numbers under a placed order until an admin has approved it.
 * Both the material requirements screen and the SR order's BOM view go through here, which is
 * what keeps the two agreeing.
 */
public final class MaterialLines {

    private static final int QTY_SCALE = 4;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private MaterialLines() {
    }

    /**
     * What one BOM needs for a line of {@code orderQty} pieces.
     * <p>
     * A BOM approved before the saved copy existed has none, so its live lines are used instead -
     * they are what was approved, and that saves having to re-approve every BOM already in use.
     * One that has never been approved at all gives nothing.
     */
    public static List<MaterialLineResponse> of(Bom bom, BigDecimal orderQty) {
        if (bom == null) {
            return List.of();
        }
        List<BomApprovedLine> approved = bom.getApprovedLines();
        if (approved.isEmpty() && bom.isStatus()) {
            approved = BomSnapshot.of(bom);
        }
        return approved.stream()
                .map(line -> new MaterialLineResponse(
                        line.getMaterialName(), line.getMaterialUid(), line.getMaterialType(),
                        line.getColour(), line.getSize(), line.getStage(), line.isDyed(),
                        line.getUnitQty(), waste(line.getWaste()),
                        required(line.getUnitQty(), line.getWaste(), orderQty),
                        line.getUnitName()))
                .toList();
    }

    /**
     * How much of a material an order needs: the amount per piece, times the pieces, plus the
     * waste that is expected on top.
     */
    public static BigDecimal required(BigDecimal unitQty, BigDecimal waste, BigDecimal orderQty) {
        if (unitQty == null || orderQty == null) {
            return BigDecimal.ZERO.setScale(QTY_SCALE, RoundingMode.HALF_UP);
        }
        BigDecimal factor = BigDecimal.ONE.add(waste(waste).divide(HUNDRED, 6, RoundingMode.HALF_UP));
        return unitQty.multiply(orderQty).multiply(factor).setScale(QTY_SCALE, RoundingMode.HALF_UP);
    }

    /** A line with no waste set wastes nothing. */
    public static BigDecimal waste(BigDecimal waste) {
        return waste == null ? BigDecimal.ZERO : waste;
    }

    public static BigDecimal scale(BigDecimal value) {
        return value.setScale(QTY_SCALE, RoundingMode.HALF_UP);
    }
}
