package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record SizeMasterCreateRequest(

        @DecimalMin(value = "0", inclusive = false) @Digits(integer = 9, fraction = 3)
        BigDecimal length,

        @DecimalMin(value = "0", inclusive = false) @Digits(integer = 9, fraction = 3)
        BigDecimal width,

        @DecimalMin(value = "0", inclusive = false) @Digits(integer = 9, fraction = 3)
        BigDecimal height,

        // uid of the unit the three dimensions are in, e.g. feet
        @Size(min = 1, max = 64)
        String unitUid,

        @NotBlank @Size(max = 100)
        String sizeName,

        // optional; a new size is active unless sent as false
        Boolean status
) {
}
