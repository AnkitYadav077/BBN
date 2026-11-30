package D.A.P.ERP.payload.request;

import D.A.P.ERP.enums.DiscountType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * One bill. Only the period and the adjustments are sent; the hiring rows and every amount are
 * worked out on the server from the order's challans, and the bill number is given there too.
 */
public record BillCreateRequest(

        // the rent order: its number, e.g. "SR-1", or its uid
        @NotBlank @Size(max = 64)
        String orderRef,

        // the billing period, both days included
        @NotNull
        LocalDate periodFrom,

        @NotNull
        LocalDate periodTo,

        // PERCENT or AMOUNT; leave it and discountValue out for no discount
        DiscountType discountType,

        @DecimalMin("0") @Digits(integer = 12, fraction = 2)
        BigDecimal discountValue,

        // left out counts as 0
        @DecimalMin("0") @DecimalMax(value = "100", message = "must be 100 or less")
        @Digits(integer = 3, fraction = 2)
        BigDecimal gstPercent,

        // none, one or many
        @Valid @Size(max = 50)
        List<BillExpenseRequest> expenses
) {
}
