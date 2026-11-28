package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One line of a rent order request. The amount is not sent: it is always
 * qty x rate per day x estimated days.
 */
public record RentOrderRequestLine(

        // only on a change to an approved order: the uid of the approved line this one keeps
        // (items[].uid of the rent order). Left out, the line is a new one
        @Size(min = 1, max = 64)
        String lineUid,

        @NotBlank @Size(max = 64)
        String itemUid,

        @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 9, fraction = 3)
        BigDecimal qty,

        // optional; the item's default rate when left out
        @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal ratePerDay,

        // optional; the order's estimated days when left out
        @Min(1) @Max(3650)
        Integer estimatedDays,

        // optional; the order's return date when left out
        LocalDate returnDate
) {
}
