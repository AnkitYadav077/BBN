package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * One "other expense" on a bill, e.g. { "name": "Transport", "amount": 500 }.
 */
public record BillExpenseRequest(

        @NotBlank @Size(max = 150)
        String name,

        @NotNull @DecimalMin("0") @Digits(integer = 12, fraction = 2)
        BigDecimal amount
) {
}
