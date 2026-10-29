package D.A.P.ERP.payload.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * A new BOM for one SKU.
 * <p>
 * All three lists are optional and independent: send one, two, all three or none. A BOM with no
 * lines at all is still a BOM, and lines can be added afterwards through the line APIs.
 */
public record BomCreateRequest(

        @NotBlank @Size(min = 1, max = 64)
        String skuUid,

        @NotBlank
        @Pattern(regexp = "^[ABCDabcd]$", message = "must be one of A, B, C or D")
        String type,

        @Size(max = 500)
        String remarks,

        @Valid
        List<BomYarnRequest> yarns,

        @Valid
        List<BomSubItemRequest> subItems,

        @Valid
        List<BomAccessoryRequest> accessories
) {
}
