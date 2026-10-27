package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * One stage of a SKU. Sent to the SKU Master APIs, never on its own.
 */
public record SkuPstageRequest(

        @NotBlank @Size(min = 1, max = 64)
        String pstageUid,

        // left out means "put it at the end"
        @Positive
        Integer sequence
) {
}
