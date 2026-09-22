package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Same as {@link UserMasterCreateRequest} without role; role is always SUPER_ADMIN.
 */
public record SuperAdminCreateRequest(

        @NotBlank @Size(max = 100)
        String username,

        @NotBlank @Email @Size(max = 128)
        String email,

        @Size(max = 100)
        String unit,

        @Size(min = 1, max = 64)
        String departmentUid,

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
