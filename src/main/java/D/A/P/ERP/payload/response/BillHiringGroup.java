package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * One "Sr. no." of the hiring detail: an order line, its rows, and the line's "Total" row.
 * The same shape before the bill is saved (the preview) and after (a saved bill).
 */
public record BillHiringGroup(
        int srNo,
        // "Material description"
        String item,
        String itemUid,
        // "UOM"
        String unit,
        BigDecimal rate,
        List<Row> rows,
        BigDecimal totalQty,
        BigDecimal totalRentalCharges,
        BigDecimal totalReturnQty
) {

    public record Row(
            String challanNo,
            LocalDate challanDate,
            BigDecimal qty,
            LocalDate fromDate,
            LocalDate toDate,
            int hiringDays,
            BigDecimal perDayRent,
            BigDecimal rentalCharges,
            // "Returned RC-1", or null while the goods are still out
            String remarks,
            BigDecimal returnQty
    ) {
    }
}
