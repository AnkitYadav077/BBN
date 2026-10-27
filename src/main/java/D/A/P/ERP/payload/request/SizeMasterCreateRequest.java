package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Every field is stored exactly as sent. Nothing is worked out by the server.
 */
public record SizeMasterCreateRequest(

        @NotBlank @Size(min = 1, max = 64)
        String unitUid,

        @NotBlank @Size(max = 150)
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
