package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Partial update of one stage on a SKU: only non-null fields are applied.
 */
public record SkuPstageUpdateRequest(

        @Size(min = 1, max = 64)
        String pstageUid,

        @Positive
        Integer sequence
) {
}
