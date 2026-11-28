package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UnitMasterCreateRequest(

        @NotBlank @Size(max = 50)
        String unitName,

        @NotBlank @Size(max = 20)
        @Pattern(regexp = "^\\s*[A-Za-z0-9./-]+\\s*$",
                message = "must contain only letters, digits and . / -, with no spaces")
        String code,

        // optional; a new unit is active unless sent as false
        Boolean status
) {
}
