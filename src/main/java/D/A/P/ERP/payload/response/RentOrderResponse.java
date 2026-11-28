package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record RentOrderResponse(
        // the order number with SR- in front, e.g. "SR-1"
        String id,
        String uid,
        String customer,
        String customerUid,
        Integer estimatedDays,
        LocalDate orderDate,
        LocalDate returnDate,
        // the sum of every line's amount
        BigDecimal totalAmount,
        // always true: an order only exists here once approved
        boolean isApproved,
        // who approved the version shown, and when
        String approvedBy,
        String approvedByUid,
        LocalDateTime approvedAt,
        List<RentOrderItemResponse> items,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
