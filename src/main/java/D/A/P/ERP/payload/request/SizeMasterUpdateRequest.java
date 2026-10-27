package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Partial update: only non-null fields are applied, and each is stored exactly as sent.
 */
public record SizeMasterUpdateRequest(

        @Size(min = 1, max = 64)
        String unitUid,

        @Size(min = 1, max = 150)
        String sizeName,

        @PositiveOrZero @Digits(integer = 9, fraction = 3)
        BigDecimal length,

        @PositiveOrZero @Digits(integer = 9, fraction = 3)
        BigDecimal width,

        @PositiveOrZero @Digits(integer = 9, fraction = 3)
        BigDecimal height,

        Boolean roundShape,

        @PositiveOrZero @Digits(integer = 4, fraction = 2)
        BigDecimal shrinkPercent,

        @PositiveOrZero @Digits(integer = 12, fraction = 6)
        BigDecimal sqMeter,

        @PositiveOrZero @Digits(integer = 12, fraction = 6)
        BigDecimal sqFt
) {
}
