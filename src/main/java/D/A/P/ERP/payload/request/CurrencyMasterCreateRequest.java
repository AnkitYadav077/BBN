package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CurrencyMasterCreateRequest(

        @NotBlank
        @Pattern(regexp = "^\s*[A-Za-z]{3}\s*$", message = "must be a 3-letter currency code like USD")
        String currencyCode,

        @Size(max = 50)
        String currencyName
) {
}
