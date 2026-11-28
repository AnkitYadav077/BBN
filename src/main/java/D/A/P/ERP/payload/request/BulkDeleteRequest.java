package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * The records to delete, by uid.
 */
public record BulkDeleteRequest(

        @NotEmpty @Size(max = 500)
        List<@NotBlank @Size(max = 64) String> uids
) {
}
