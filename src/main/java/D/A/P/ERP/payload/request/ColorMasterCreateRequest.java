package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ColorMasterCreateRequest(

        @NotBlank @Size(max = 50)
        String colorName,

        // optional; a new one is active unless sent as false
        Boolean status
) {
}
