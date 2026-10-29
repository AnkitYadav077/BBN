package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * What a new yarn is made of.
 * The links marked optional may be left out; the row simply has none.
 * {@code status} is true unless the row is created switched off.
 */
public record YarnMasterCreateRequest(

    @NotBlank @Size(max = 150)
    @Pattern(regexp = "^\\s*[A-Za-z0-9][A-Za-z0-9 &()./'%-]*$",
            message = "must start with a letter or digit and contain only letters, digits, spaces and & ( ) . / ' % -")
    String yarnName,

    @Size(max = 50)
    String code,

    @NotBlank @Size(min = 1, max = 64)
    String colourUid,

    @Size(min = 1, max = 64)
    String unitUid,

    @Size(min = 1, max = 64)
    String yarnGroupUid,

    Boolean status
) {
}
