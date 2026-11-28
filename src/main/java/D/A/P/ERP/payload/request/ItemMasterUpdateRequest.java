package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Partial update: only non-null fields are applied.
 */
public record ItemMasterUpdateRequest(

        @Size(min = 1, max = 150)
        @Pattern(regexp = ".*\\S.*", message = "must not be blank")
        String itemName,

        @Size(min = 1, max = 64)
        String itemTypeUid,

        @Size(min = 1, max = 64)
        String unitUid,

        @Size(min = 1, max = 64)
        String qualityUid,

        @Size(min = 1, max = 64)
        String sizeUid,

        @Size(min = 1, max = 64)
        String colorUid,

        @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal defaultRate,

        @DecimalMin("0") @Digits(integer = 9, fraction = 3)
        BigDecimal unitWeight,

        Boolean status
) {
}
