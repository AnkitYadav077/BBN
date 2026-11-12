package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One material being bought on a purchase order.
 * <p>
 * {@code materialUid}, {@code colour} and {@code unit} together say which requirement row this
 * fills, and they have to be exactly the three the requirements call gave back - that is how the
 * order is matched to the requirement when the balance is worked out. Send them through
 * unchanged.
 */
public record PurchaseOrderItemRequest(

        /** Which SR order this line buys for. Lines of one save may name different ones. */
        @NotBlank @Size(min = 1, max = 64)
        String srOrderUid,

        /**
         * Which supplier this line is being bought from.
         * <p>
         * A purchase order carries one supplier, so a save whose lines name three suppliers is
         * written as three orders with three numbers - one each. It is on the line so the lot
         * can go in one request.
         */
        @NotBlank @Size(min = 1, max = 64)
        String vendorUid,

        /**
         * When this supplier is to deliver. It sits here beside the supplier because the two go
         * together: a save split across three suppliers is three orders, and each may have been
         * promised a different week.
         * <p>
         * Every line naming the same supplier has to carry the same pair, since they become the
         * one order's dates. Both are optional; leave them off and the order has none.
         */
        LocalDate deliveryStartDate,

        LocalDate deliveryEndDate,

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

        /**
         * For a sub item only: {@code JOB_WORK} or {@code PURCHASE}, in any case. Sending it on
         * a yarn or accessory line is refused, because the question does not arise there.
         * <p>
         * {@code JOB_WORK} is what makes the order carry the raw material going out with it.
         */
        @Pattern(regexp = "^(?i)(JOB_WORK|PURCHASE)$", message = "must be JOB_WORK or PURCHASE")
        String subItemType,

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
