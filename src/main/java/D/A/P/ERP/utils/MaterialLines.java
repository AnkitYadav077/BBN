package D.A.P.ERP.utils;

import D.A.P.ERP.entity.Bom;
import D.A.P.ERP.entity.SubItemBom;
import D.A.P.ERP.entity.core.ApprovedBomLine;
import D.A.P.ERP.payload.response.MaterialLineResponse;
import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Turns a BOM into the materials an order line needs.
 * <p>
 * Always reads the copy taken when the BOM was last <strong>approved</strong>, never its live
 * lines, so an edit cannot move the numbers under a placed order until an admin has approved it.
 * Both the material requirements screen and the SR order's BOM view go through here, which is
 * what keeps the two agreeing.
 * <p>
 * A sub item on the BOM may be made in the factory rather than bought in, and then it has a BOM
 * of its own. Where it does, that BOM is opened too and its materials come back under the sub
 * item, one level deeper - and again for any sub item on that, as far down as it goes. The sub
 * item itself stays in the list: that many of it still have to be made, and making them is what
 * needs the materials below it.
 */
@Slf4j
public final class MaterialLines {

    private static final int QTY_SCALE = 4;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /**
     * How far down a BOM is opened. Sub item BOMs are checked for loops as they are saved, so
     * this should never be reached; it is here so that a loop let in another way cannot hang the
     * report.
     */
    private static final int MAX_DEPTH = 10;

    private MaterialLines() {
    }

    /**
     * What one BOM needs for a line of {@code orderQty} pieces, without opening the sub items on
     * it. Use {@link #of(Bom, BigDecimal, Function)} to follow those down as well.
     */
    public static List<MaterialLineResponse> of(Bom bom, BigDecimal orderQty) {
        return of(bom, orderQty, null);
    }

    /**
     * What one BOM needs for a line of {@code orderQty} pieces, opening any sub item that has a
     * BOM of its own.
     * <p>
     * A BOM approved before the saved copy existed has none, so its live lines are used instead -
     * they are what was approved, and that saves having to re-approve every BOM already in use.
     * One that has never been approved at all gives nothing.
     *
     * @param subItemBoms finds a sub item's own BOM by the sub item's uid, or returns null when it
     *                    has none. Pass null to leave sub items unopened.
     */
    public static List<MaterialLineResponse> of(Bom bom, BigDecimal orderQty,
                                                Function<String, SubItemBom> subItemBoms) {
        if (bom == null) {
            return List.of();
        }
        List<MaterialLineResponse> out = new ArrayList<>();
        walk(out, approvedLinesOf(bom), orderQty, 0, null, null, subItemBoms, new LinkedHashSet<>());
        return out;
    }

    /**
     * Adds one BOM's lines to the list, then does the same for the BOM of every sub item among
     * them.
     *
     * @param ownerQty how many of the thing this BOM makes are needed - the order quantity at the
     *                 top, and a sub item's own requirement one level down
     * @param path     the sub items already open above this point, so a loop stops rather than
     *                 going round for ever
     */
    private static void walk(List<MaterialLineResponse> out, List<? extends ApprovedBomLine> lines,
                             BigDecimal ownerQty, int level, String parent, String parentUid,
                             Function<String, SubItemBom> subItemBoms, Set<String> path) {
        for (ApprovedBomLine line : lines) {
            BigDecimal reqd = required(line.getUnitQty(), line.getWaste(), ownerQty);
            out.add(new MaterialLineResponse(
                    line.getMaterialName(), line.getMaterialUid(), line.getMaterialType(),
                    line.getColour(), line.getSize(), line.getStage(), line.isDyed(),
                    line.getUnitQty(), waste(line.getWaste()), reqd, line.getUnitName(),
                    level, parent, parentUid));

            if (subItemBoms == null || !"SUB_ITEM".equals(line.getMaterialType())) {
                continue;
            }
            if (level + 1 >= MAX_DEPTH) {
                log.warn("Sub item BOM nesting stopped at depth {}: subItemUid={}", MAX_DEPTH,
                        line.getMaterialUid());
                continue;
            }
            // a sub item already open above this one would send the walk round in a circle
            if (!path.add(line.getMaterialUid())) {
                log.warn("Sub item BOM loop ignored: subItemUid={}, open={}", line.getMaterialUid(),
                        path);
                continue;
            }
            SubItemBom child = subItemBoms.apply(line.getMaterialUid());
            if (child != null) {
                walk(out, approvedLinesOf(child), reqd, level + 1, line.getMaterialName(),
                        line.getMaterialUid(), subItemBoms, path);
            }
            path.remove(line.getMaterialUid());
        }
    }

    /**
     * A BOM's lines as they were last approved. One approved before the saved copy existed has
     * none, so its live lines are read instead; one never approved gives nothing at all.
     */
    private static List<? extends ApprovedBomLine> approvedLinesOf(Bom bom) {
        List<? extends ApprovedBomLine> approved = bom.getApprovedLines();
        if (approved.isEmpty() && bom.isStatus()) {
            return BomSnapshot.of(bom);
        }
        return approved;
    }

    private static List<? extends ApprovedBomLine> approvedLinesOf(SubItemBom bom) {
        List<? extends ApprovedBomLine> approved = bom.getApprovedLines();
        if (approved.isEmpty() && bom.isStatus()) {
            return SubItemBomSnapshot.of(bom);
        }
        return approved;
    }

    /**
     * How much of a material is needed: the amount per one of whatever it hangs off, times how
     * many of those, plus the waste that is expected on top.
     */
    public static BigDecimal required(BigDecimal unitQty, BigDecimal waste, BigDecimal ownerQty) {
        if (unitQty == null || ownerQty == null) {
            return BigDecimal.ZERO.setScale(QTY_SCALE, RoundingMode.HALF_UP);
        }
        BigDecimal factor = BigDecimal.ONE.add(waste(waste).divide(HUNDRED, 6, RoundingMode.HALF_UP));
        return unitQty.multiply(ownerQty).multiply(factor).setScale(QTY_SCALE, RoundingMode.HALF_UP);
    }

    /** A line with no waste set wastes nothing. */
    public static BigDecimal waste(BigDecimal waste) {
        return waste == null ? BigDecimal.ZERO : waste;
    }

    public static BigDecimal scale(BigDecimal value) {
        return value.setScale(QTY_SCALE, RoundingMode.HALF_UP);
    }
}
