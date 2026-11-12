package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Used for both create and update. The name is saved trimmed, exactly as typed otherwise.
 */
public record MaterialTypeMasterRequest(
        @NotBlank @Size(max = 100)
        @Pattern(regexp = "^\s*[A-Za-z0-9][A-Za-z0-9 &()./'%-]*$",
                message = "must start with a letter or digit and contain only letters, digits, spaces and & ( ) . / ' % -")
        String materialTypeName
) {
}
