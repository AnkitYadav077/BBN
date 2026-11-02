package D.A.P.ERP.utils;

import D.A.P.ERP.entity.OrderedItem;
import D.A.P.ERP.entity.SROrder;
import D.A.P.ERP.entity.SROrderApprovedItem;

import java.util.ArrayList;
import java.util.List;

/**
 * Copies an order's lines as they stand, for {@code SROrderService} to save when the order is
 * approved.
 * <p>
 * Only what material requirements are worked out from is copied - the SKU, the quantity and the
 * BOM the line is made to. A rate, a remark or a percentage does not change what has to be
 * bought, so it is neither copied nor able to send the order back for approval.
 *
 * @see BomSnapshot the same arrangement one level down, for a BOM's lines
 */
public final class SROrderSnapshot {

    private SROrderSnapshot() {
    }

    public static List<SROrderApprovedItem> of(SROrder order) {
        List<SROrderApprovedItem> lines = new ArrayList<>(order.getItems().size());
        for (OrderedItem item : order.getItems()) {
            SROrderApprovedItem line = new SROrderApprovedItem();
            line.setSku(item.getSku());
            line.setItemUid(item.getUid());
            line.setBomType(item.getBomType());
            line.setQty(item.getQty());
            line.setLineOrder(lines.size());
            lines.add(line);
        }
        return lines;
    }
}
