package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record QualityMasterCreateRequest(

        @NotBlank @Size(max = 100)
        String qualityName,

        // optional; a new one is active unless sent as false
        Boolean status
) {
}
