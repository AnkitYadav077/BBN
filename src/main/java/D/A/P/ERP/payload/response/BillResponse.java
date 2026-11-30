package D.A.P.ERP.payload.response;

import D.A.P.ERP.enums.DiscountType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * A saved bill as it is printed: who it is billed to, the period, every hiring row and every
 * amount, all as they were when the bill was made.
 */
public record BillResponse(
        String billNo,
        String uid,
        String orderNo,
        String orderUid,
        LocalDate orderDate,
        BilledTo billedTo,
        LocalDate periodFrom,
        LocalDate periodTo,
        List<BillHiringGroup> items,
        BigDecimal rentalCharges,
        // null when no discount was given
        DiscountType discountType,
        BigDecimal discountValue,
        BigDecimal discountAmount,
        BigDecimal taxableAmount,
        BigDecimal gstPercent,
        BigDecimal gstAmount,
        List<Expense> expenses,
        BigDecimal otherExpensesTotal,
        BigDecimal billTotal,
        String createdBy,
        LocalDateTime createdDate
) {

    public record BilledTo(
            String customer,
            String customerUid,
            String billingAddress,
            String billingCity,
            String billingState,
            String billingPin,
            String billingGstin,
            String phone,
            String email
    ) {
    }

    public record Expense(String uid, String name, BigDecimal amount) {
    }
}
