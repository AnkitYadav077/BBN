package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Partial update of a BOM's own fields. The SKU cannot be changed - a BOM belongs to the SKU it
 * was made for - and the lists are not accepted here; lines are added and removed one at a time
 * through the line APIs.
 */
public record BomUpdateRequest(

        @Pattern(regexp = "^[ABCDabcd]$", message = "must be one of A, B, C or D")
        String type,

        @Size(max = 500)
        String remarks,

        Boolean status
) {
}
