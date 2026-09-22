package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginIdUpdateRequest(

        // required only when users change their own login id
        String currentPassword,

        @NotBlank @Size(max = 64)
        String newLoginId
) {
}
