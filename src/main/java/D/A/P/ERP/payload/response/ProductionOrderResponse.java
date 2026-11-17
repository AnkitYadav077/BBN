package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * One production order, with its lines and what they come to.
 */
public record ProductionOrderResponse(
        Long id,
        String uid,
        String poNo,
        /** Every SR order this one covers, in the order its lines first name them. */
        List<String> srNos,
        String vendor,
        String vendorUid,
        String vendorCode,
        String pstage,
        String pstageUid,
        /** JOB_WORK, PURCHASE or PURCHASE_WITH_RAW_MATERIAL. */
        String type,
        LocalDate poDate,
        LocalDate deliveryDate,
        String purchaseConcern,
        String purchaseConcernUid,
        String deliverTo,
        String deliverToUid,
        String remarks,
        boolean isApprove,
        List<ProductionOrderItemResponse> items,
        /** The screen's PIECES total: every line's quantity added up. */
        BigDecimal pieces,
        BigDecimal amount,
        BigDecimal gstAmount,
        BigDecimal totalAmount,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
