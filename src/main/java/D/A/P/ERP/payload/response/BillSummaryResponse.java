package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One row of the bill register.
 */
public record BillSummaryResponse(
        String billNo,
        String uid,
        String orderNo,
        String orderUid,
        String customer,
        LocalDate periodFrom,
        LocalDate periodTo,
        BigDecimal rentalCharges,
        BigDecimal discountAmount,
        BigDecimal otherExpensesTotal,
        BigDecimal gstPercent,
        BigDecimal gstAmount,
        BigDecimal billTotal,
        LocalDateTime createdDate,
        String createdBy
) {
}
