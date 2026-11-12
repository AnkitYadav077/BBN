package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * One purchase order, with its lines and what they come to.
 */
public record PurchaseOrderResponse(
        Long id,
        String uid,
        String poNo,
        /** Every SR order this one covers, in the order its lines first name them. */
        List<String> srNos,
        String vendor,
        String vendorUid,
        String vendorCode,
        LocalDate poDate,
        LocalDate deliveryStartDate,
        LocalDate deliveryEndDate,
        String purchaseConcern,
        String purchaseConcernUid,
        String deliverTo,
        String deliverToUid,
        String remarks,
        boolean isApprove,
        List<PurchaseOrderItemResponse> items,
        BigDecimal amount,
        BigDecimal gstAmount,
        BigDecimal totalAmount,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
