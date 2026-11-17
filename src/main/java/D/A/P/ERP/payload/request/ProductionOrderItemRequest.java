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
 * One SKU being given out on a production order.
 * <p>
 * The stage is not here - it is on the request, because one order is one stage. What identifies
 * the balance this line comes off is the SR order, the SKU and that stage together, so those
 * three have to name a SKU the SR order was actually approved for, at a stage that SKU actually
 * goes through.
 */
public record ProductionOrderItemRequest(

        /** Which SR order these pieces are being made for. */
        @NotBlank @Size(min = 1, max = 64)
        String srOrderUid,

        @NotBlank @Size(min = 1, max = 64)
        String skuUid,

        /** How many pieces. Never more than the stage has left - the save is refused if it is. */
        @NotNull @Positive(message = "must be more than 0")
        @Digits(integer = 14, fraction = 4)
        BigDecimal qty,

        /** What the vendor is paid for one piece. */
        @PositiveOrZero @Digits(integer = 14, fraction = 4)
        BigDecimal rate,

        @PositiveOrZero @DecimalMax(value = "100.00", message = "must be 100 or less")
        @Digits(integer = 4, fraction = 2)
        BigDecimal gstPercent
) {
}
