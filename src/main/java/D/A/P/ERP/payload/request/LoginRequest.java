package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(

        @NotBlank
        String loginId,

        @NotBlank
        String password
) {
}
