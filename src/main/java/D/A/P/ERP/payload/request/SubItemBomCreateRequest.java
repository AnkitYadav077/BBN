package D.A.P.ERP.payload.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * A new BOM for one sub item: what the sub item itself is made of.
 * <p>
 * Both lists are optional and independent: send one, both or neither. A BOM with no lines at all
 * is still a BOM, and lines can be added afterwards through the line APIs.
 * <p>
 * There is no type here. A sub item has one BOM, not four - see {@code SubItemBom}.
 */
public record SubItemBomCreateRequest(
        @NotBlank @Size(min = 1, max = 64)
        String subItemUid,

        @Size(max = 500)
        String remarks,

        @Valid
        List<BomYarnRequest> yarns,

        @Valid
        List<BomSubItemRequest> subItems
) {
}
