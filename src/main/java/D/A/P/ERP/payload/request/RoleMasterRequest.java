package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Used for both create and update. The name is saved in upper case with spaces turned into underscores.
 */
public record RoleMasterRequest(

        @NotBlank @Size(max = 50)
        @Pattern(regexp = "^\\s*[A-Za-z][A-Za-z0-9 _]*$",
                message = "must start with a letter and contain only letters, digits, spaces and underscores")
        String roleName
) {
}
