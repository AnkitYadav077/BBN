package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * One material being bought on a purchase order.
 * <p>
 * {@code materialUid}, {@code colour} and {@code unit} together say which requirement row this
 * fills, and they have to be exactly the three the requirements call gave back - that is how the
 * order is matched to the requirement when the balance is worked out. Send them through
 * unchanged.
 */
public record PurchaseOrderItemRequest(

        @NotBlank @Size(min = 1, max = 64)
        String materialUid,

        /** The colour from the requirement row, or left out when that row had none. */
        @Size(max = 100)
        String colour,

        /** The unit from the requirement row, or left out when that row had none. */
        @Size(max = 50)
        String unit,

        @Size(min = 1, max = 64)
        String pstageUid,

        @NotNull @Positive(message = "must be more than 0")
        @Digits(integer = 14, fraction = 4)
        BigDecimal qty,

        @PositiveOrZero @Digits(integer = 14, fraction = 4)
        BigDecimal rate,

        @PositiveOrZero @DecimalMax(value = "100.00", message = "must be 100 or less")
        @Digits(integer = 4, fraction = 2)
        BigDecimal gstPercent
) {
}
