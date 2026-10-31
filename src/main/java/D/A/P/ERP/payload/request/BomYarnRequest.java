package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * One yarn line of a BOM. Only the yarn and the quantity are needed; the unit, the stage and the
 * colour can be filled in later.
 */
public record BomYarnRequest(

        @NotBlank @Size(min = 1, max = 64)
        String yarnUid,

        @NotNull @PositiveOrZero @Digits(integer = 14, fraction = 4)
        BigDecimal qty,

        @PositiveOrZero @DecimalMax(value = "100.00", message = "must be 100 or less")
        @Digits(integer = 4, fraction = 2)
        BigDecimal waste,

        @Size(min = 1, max = 64)
        String unitUid,

        @Size(min = 1, max = 64)
        String pstageUid,

        @Size(min = 1, max = 64)
        String colourUid,

        Boolean isDyeing,

        Boolean isConing
) {
}
