package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * One line of an SR order. Sent inside the SR Order create and update payloads.
 */
public record OrderedItemRequest(

        @NotBlank @Size(min = 1, max = 64)
        String skuUid,

        @PositiveOrZero @Digits(integer = 15, fraction = 3)
        BigDecimal qty,

        @PositiveOrZero @Digits(integer = 14, fraction = 4)
        BigDecimal rate,

        @Size(min = 1, max = 64)
        String prodHeadUid,

        @PositiveOrZero @DecimalMax(value = "100.00", message = "must be 100 or less")
        @Digits(integer = 4, fraction = 2)
        BigDecimal orderPercent,

        @PositiveOrZero @DecimalMax(value = "100.00", message = "must be 100 or less")
        @Digits(integer = 4, fraction = 2)
        BigDecimal prodPercent,

        @Size(max = 500)
        String remarks,

        @Pattern(regexp = "^[ABCDabcd]$", message = "must be one of A, B, C or D")
        String bomType
) {
}
