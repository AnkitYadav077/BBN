package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Used for both create and update. The name is saved trimmed, exactly as typed otherwise.
 */
public record PlantUnitMasterRequest(

        @NotBlank @Size(max = 100)
        @Pattern(regexp = "^\s*[A-Za-z0-9][A-Za-z0-9 &()./'-]*$",
                message = "must start with a letter or digit and contain only letters, digits, spaces and & ( ) . / ' -")
        String plantUnitName,

        // the address is optional; only the shape of what is sent is checked

        @Size(max = 500)
        String addressLine1,

        @Size(max = 500)
        String addressLine2,

        @Size(max = 100)
        String city,

        @Pattern(regexp = "^[0-9]{6}$", message = "must be exactly 6 digits")
        String pinCode,

        @Size(max = 100)
        String state
) {
}
