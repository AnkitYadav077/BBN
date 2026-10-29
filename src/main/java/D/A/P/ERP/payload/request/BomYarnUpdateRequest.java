package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Partial update of one yarn line: only the fields sent are changed.
 */
public record BomYarnUpdateRequest(

        @Size(min = 1, max = 64)
        String yarnUid,

        @PositiveOrZero @Digits(integer = 14, fraction = 4)
        BigDecimal qty,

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
