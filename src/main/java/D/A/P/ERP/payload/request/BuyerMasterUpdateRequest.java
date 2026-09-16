package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Partial update: only non-null fields are applied.
 */
public record BuyerMasterUpdateRequest(

        @Size(min = 1, max = 150)
        String buyerName,

        @Size(min = 1, max = 50)
        String buyerCode,

        @Size(max = 500)
        String address,

        @Size(max = 100)
        String city,

        @Size(min = 1, max = 100)
        String country,

        @Size(max = 100)
        String contactPerson,

        @Email @Size(max = 128)
        String email,

        @Size(max = 150)
        String buyingHouse,

        @Size(max = 150)
        String bankName,

        @Size(max = 500)
        String bankAddress,

        @Size(max = 100)
        String paymentTerm,

        @Size(max = 100)
        String ecgc,

        @Pattern(regexp = "^[A-Z]{3}$", message = "must be a 3-letter currency code like USD")
        String currency
) {
}
