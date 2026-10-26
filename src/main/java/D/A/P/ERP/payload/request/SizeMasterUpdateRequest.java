package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Partial update: only non-null fields are applied. The name and the two areas are worked out
 * again from whatever the size ends up with.
 */
public record SizeMasterUpdateRequest(

        @Size(min = 1, max = 64)
        String unitUid,

        @PositiveOrZero @Digits(integer = 9, fraction = 3)
        BigDecimal length,

        @PositiveOrZero @Digits(integer = 9, fraction = 3)
        BigDecimal width,

        @PositiveOrZero @Digits(integer = 9, fraction = 3)
        BigDecimal height,

        Boolean roundShape,

        @PositiveOrZero @Digits(integer = 4, fraction = 2)
        BigDecimal shrinkPercent
) {
}
