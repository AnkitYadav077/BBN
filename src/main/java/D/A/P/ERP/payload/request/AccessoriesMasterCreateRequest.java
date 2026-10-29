package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Every field is required: all of them together are what makes the row unique, so a missing one
 * would leave rows that cannot be told apart.
 */
public record AccessoriesMasterCreateRequest(

    @NotBlank @Size(max = 150)
    @Pattern(regexp = "^\\s*[A-Za-z0-9][A-Za-z0-9 &()./'%-]*$",
            message = "must start with a letter or digit and contain only letters, digits, spaces and & ( ) . / ' % -")
    String accessoriesName,

    @NotBlank @Size(min = 1, max = 64)
    String sizeUid,

    @NotBlank @Size(max = 100)
    @Pattern(regexp = "^\\s*[A-Za-z0-9][A-Za-z0-9 &()./'%-]*$",
            message = "must start with a letter or digit and contain only letters, digits, spaces and & ( ) . / ' % -")
    String quality
) {
}
