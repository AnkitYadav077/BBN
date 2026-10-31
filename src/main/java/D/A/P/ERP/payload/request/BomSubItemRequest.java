package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * One sub item line of a BOM. Only the sub item and the quantity are needed; the unit and the
 * stage can be filled in later.
 */
public record BomSubItemRequest(

        @NotBlank @Size(min = 1, max = 64)
        String subItemUid,

        @NotNull @PositiveOrZero @Digits(integer = 14, fraction = 4)
        BigDecimal qty,

        @PositiveOrZero @DecimalMax(value = "100.00", message = "must be 100 or less")
        @Digits(integer = 4, fraction = 2)
        BigDecimal waste,

        @Size(min = 1, max = 64)
        String unitUid,

        @Size(min = 1, max = 64)
        String pstageUid
) {
}
