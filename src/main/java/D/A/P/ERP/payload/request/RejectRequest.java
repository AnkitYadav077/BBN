package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Why a request was refused; shown to whoever raised it.
 */
public record RejectRequest(

        @NotBlank @Size(max = 500)
        String reason
) {
}
