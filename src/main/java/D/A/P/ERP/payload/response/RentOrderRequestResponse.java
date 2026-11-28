package D.A.P.ERP.payload.response;

import D.A.P.ERP.enums.RequestStatus;
import D.A.P.ERP.enums.RequestType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record RentOrderRequestResponse(
        // the request number with RQ- in front, e.g. "RQ-1"
        String id,
        String uid,
        RequestType requestType,
        RequestStatus status,
        // UPDATE: the order being changed. CREATE: null until approved, then the order made from it
        String orderNo,
        String orderUid,
        String customer,
        String customerUid,
        Integer estimatedDays,
        LocalDate orderDate,
        LocalDate returnDate,
        BigDecimal totalAmount,
        List<RentOrderRequestItemResponse> items,
        String requestedBy,
        String requestedByUid,
        LocalDateTime requestedAt,
        String decidedBy,
        String decidedByUid,
        LocalDateTime decidedAt,
        String rejectionReason,
        // only when one request is fetched, and only for a pending UPDATE: the order as it is now,
        // so the approver can compare it with what is asked for
        RentOrderResponse currentOrder,
        LocalDateTime lastModifiedDate
) {
}
