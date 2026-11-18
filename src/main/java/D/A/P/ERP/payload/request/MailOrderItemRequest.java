package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * One line of an order read out of a mail, as an admin adds or corrects it.
 * <p>
 * Used both to add a line the reading missed and to fix one it got wrong. Sending
 * {@code skuUid} is how an admin points a line at the right SKU; leaving it empty on a line that
 * matched nothing is how they say "this really is a new design", and approving will create it.
 */
public record MailOrderItemRequest(

        /** The SKU this line is for. Leave it out and approving creates one from the text below. */
        @Size(min = 1, max = 64)
        String skuUid,

        /**
         * Who is responsible for producing this SKU. It goes straight onto the SR order's line
         * when the mail is approved.
         * <p>
         * Per line, not per order, because four SKUs on one order can have four different people
         * behind them. The order has one of its own as well - {@code productHeadUid} on
         * {@code MailOrderUpdateRequest} - and the two are independent: setting the order's does
         * not fill in the lines, exactly as it does not on the SR order create API.
         */
        @Size(min = 1, max = 64)
        String prodHeadUid,

        @Size(max = 200)
        String itemCode,

        @Size(max = 500)
        String itemName,

        @Size(max = 200)
        String size,

        @Size(max = 200)
        String colour,

        @Size(max = 100)
        String unit,

        @PositiveOrZero @Digits(integer = 15, fraction = 3)
        BigDecimal qty,

        @PositiveOrZero @Digits(integer = 14, fraction = 4)
        BigDecimal rate,

        @Size(max = 500)
        String remarks
) {
}
