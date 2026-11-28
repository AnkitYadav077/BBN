package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Partial update: only non-null fields are applied.
 */
public record CustomerMasterUpdateRequest(

        @Size(min = 1, max = 150)
        @Pattern(regexp = ".*\\S.*", message = "must not be blank")
        String customerName,

        @Size(max = 100)
        String contactPerson,

        @Pattern(regexp = "^[0-9]{10}$", message = "must be exactly 10 digits")
        String phone,

        @Email @Size(max = 128)
        String email,

        @Size(max = 500)
        String billingAddress,

        @Size(max = 100)
        String billingCity,

        @Size(max = 100)
        String billingState,

        @Pattern(regexp = "^[1-9][0-9]{5}$", message = "must be a 6 digit PIN code")
        String billingPin,

        @Pattern(regexp = "^(?i)[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$",
                message = "must be a valid 15 character GSTIN, e.g. 27ABCDE1234F1Z5")
        String billingGstin,

        @Size(max = 500)
        String deliveryAddress,

        @Size(max = 100)
        String deliveryCity,

        @Size(max = 100)
        String deliveryState,

        @Pattern(regexp = "^[1-9][0-9]{5}$", message = "must be a 6 digit PIN code")
        String deliveryPin,

        Boolean status
) {
}
