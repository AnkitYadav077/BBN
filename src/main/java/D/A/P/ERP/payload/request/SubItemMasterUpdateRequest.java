package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Partial update: only the fields sent are changed. A field left out, or sent as null, stays as
 * it is - this API cannot clear a value or unlink a master.
 */
public record SubItemMasterUpdateRequest(

    @Size(min = 1, max = 150)
    @Pattern(regexp = "^\\s*[A-Za-z0-9][A-Za-z0-9 &()./'%-]*$",
            message = "must start with a letter or digit and contain only letters, digits, spaces and & ( ) . / ' % -")
    String itemName,

    @Size(min = 1, max = 64)
    String colourUid,

    @Size(min = 1, max = 64)
    String sizeUid,

    @Size(min = 1, max = 64)
    String materialTypeUid,

    @Size(min = 1, max = 64)
    String unitUid,

    Boolean status
) {
}
