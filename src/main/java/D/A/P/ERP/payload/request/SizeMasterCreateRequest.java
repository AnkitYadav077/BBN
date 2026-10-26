package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * sizeName, sqMeter and sqFt are not accepted here: the server works them out.
 */
public record SizeMasterCreateRequest(

        @NotBlank @Size(min = 1, max = 64)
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
