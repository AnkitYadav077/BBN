package D.A.P.ERP.payload.request;

import D.A.P.ERP.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UserMasterCreateRequest(

        @NotBlank
        String adminUid,

        @NotBlank @Size(max = 100)
        String username,

        @NotBlank @Email @Size(max = 128)
        String email,

        @NotNull
        Role role,

        @Size(max = 100)
        String unit,

        @Size(max = 100)
        String department,

        @Pattern(regexp = "^[0-9]{10,15}$", message = "must be 10 to 15 digits")
        String phoneNo,

        @NotBlank @Size(max = 64)
        String loginId,

        @NotBlank @Size(min = 8, max = 64)
        String password,

        @NotBlank
        String confirmPassword
) {
}
