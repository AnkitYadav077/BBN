package D.A.P.ERP.entity.core;

import java.math.BigDecimal;

/**
 * One line of a bill of material as it stood when that BOM was last approved.
 * <p>
 * A SKU's BOM and a sub item's BOM keep their approved copies in tables of their own, but the
 * rows hold the same things, and material requirements walk from one into the other: a sub item
 * on a SKU's BOM is made to the sub item's own BOM, which may name another sub item again. This
 * is what lets that walk read both without caring which it is standing on.
 *
 * @see D.A.P.ERP.entity.BomApprovedLine
 * @see D.A.P.ERP.entity.SubItemBomApprovedLine
 */
public interface ApprovedBomLine {

    /** YARN, SUB_ITEM or ACCESSORIES - which master {@link #getMaterialUid()} belongs to. */
    String getMaterialType();

    String getMaterialUid();

    String getMaterialName();

    String getColour();

    String getSize();

    String getStage();

    boolean isDyed();

    /** How much of this material one of whatever owns the BOM takes. */
    BigDecimal getUnitQty();

    /** The waste percentage, or null when none is set. */
    BigDecimal getWaste();

    String getUnitName();

    int getLineOrder();
}
