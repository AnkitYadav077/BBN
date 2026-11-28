package D.A.P.ERP.payload.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * One row of a bulk update: which record, and the same partial update the single PATCH takes.
 */
public record BulkUpdateItem<T>(

        @NotBlank @Size(max = 64)
        String uid,

        @NotNull @Valid
        T data
) {
}
