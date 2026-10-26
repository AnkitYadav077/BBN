package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UnitMasterCreateRequest(

        @NotBlank @Size(max = 50)
        @Pattern(regexp = "^\s*[A-Za-z][A-Za-z0-9 .]*$",
                message = "must start with a letter and contain only letters, digits, spaces and dots")
        String unitName,

        @DecimalMin(value = "0.000000001", message = "must be greater than 0")
        @Digits(integer = 9, fraction = 9)
        BigDecimal metersPerUnit
) {
}
