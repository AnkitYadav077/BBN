package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Partial update: only non-null fields are applied. Login id and password cannot be changed here.
 */
public record UserMasterUpdateRequest(

        @Size(min = 1, max = 100)
        String username,

        @Email @Size(max = 128)
        String email,

        @Size(min = 1, max = 64)
        String roleUid,

        @Size(max = 100)
        String unit,

        @Size(min = 1, max = 64)
        String departmentUid,

        @Pattern(regexp = "^[0-9]{10,15}$", message = "must be 10 to 15 digits")
        String phoneNo
) {
}
