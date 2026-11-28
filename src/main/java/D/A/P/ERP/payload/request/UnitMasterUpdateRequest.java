package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Partial update: only non-null fields are applied.
 */
public record UnitMasterUpdateRequest(

        @Size(min = 1, max = 50)
        @Pattern(regexp = ".*\\S.*", message = "must not be blank")
        String unitName,

        @Size(min = 1, max = 20)
        @Pattern(regexp = "^\\s*[A-Za-z0-9./-]+\\s*$",
                message = "must contain only letters, digits and . / -, with no spaces")
        String code,

        Boolean status
) {
}
