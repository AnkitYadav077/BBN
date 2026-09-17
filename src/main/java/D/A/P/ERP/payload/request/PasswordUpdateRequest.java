package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordUpdateRequest(

        // required only when users change their own password
        String currentPassword,

        @NotBlank @Size(min = 8, max = 64)
        String newPassword,

        @NotBlank
        String confirmPassword
) {
}
