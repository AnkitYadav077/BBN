package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Partial update: only non-null fields are applied.
 */
public record QualityMasterUpdateRequest(

        @Size(min = 1, max = 100)
        @Pattern(regexp = ".*\\S.*", message = "must not be blank")
        String qualityName,

        Boolean status
) {
}
