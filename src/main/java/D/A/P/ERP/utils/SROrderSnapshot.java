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
 * The whole line is copied, so the approved order can be shown complete. That is a wider set than
 * the fields which send an order back for approval - see {@code SROrderService.APPROVAL_FIELDS}.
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
            line.setRate(item.getRate());
            line.setProdHead(item.getProdHead());
            line.setOrderPercent(item.getOrderPercent());
            line.setProdPercent(item.getProdPercent());
            line.setRemarks(item.getRemarks());
            line.setLineOrder(lines.size());
            lines.add(line);
        }
        return lines;
    }
}
