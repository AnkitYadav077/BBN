package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Size;

/**
 * Partial update of a sub item BOM's own fields. The sub item cannot be changed - a BOM belongs
 * to the sub item it was made for - and the lists are not accepted here; lines are added and
 * removed one at a time through the line APIs.
 */
public record SubItemBomUpdateRequest(
        @Size(max = 500)
        String remarks,

        Boolean status
) {
}
