package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RentOrderRequestItemResponse(
        String uid,
        // the approved line this one changes; null for a new line
        String lineUid,
        String item,
        String itemUid,
        BigDecimal qty,
        BigDecimal ratePerDay,
        BigDecimal amount,
        Integer estimatedDays,
        LocalDate returnDate
) {
}
