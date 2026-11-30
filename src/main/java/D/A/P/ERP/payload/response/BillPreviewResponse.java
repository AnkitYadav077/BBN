package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * What a bill for one order and period would hold, before it is saved: the order, where its last
 * bill ended, and the hiring detail with its rental charges. Discount, GST and other expenses are
 * added when the bill is saved.
 */
public record BillPreviewResponse(
        String orderNo,
        String orderUid,
        String customer,
        String customerUid,
        LocalDate orderDate,
        // null before the order's first bill
        LastBill lastBill,
        // the first day still to bill
        LocalDate nextFrom,
        LocalDate periodFrom,
        LocalDate periodTo,
        List<BillHiringGroup> items,
        BigDecimal rentalCharges
) {

    public record LastBill(String billNo, String billUid, LocalDate periodFrom, LocalDate periodTo) {
    }
}
