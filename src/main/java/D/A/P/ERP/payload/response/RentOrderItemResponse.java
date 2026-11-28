package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RentOrderItemResponse(
        String uid,
        String item,
        String itemUid,
        BigDecimal qty,
        BigDecimal ratePerDay,
        BigDecimal amount,
        Integer estimatedDays,
        LocalDate returnDate
) {
}
