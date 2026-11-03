package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Used for both create and update.
 * <p>
 * <strong>Every field is optional.</strong> On a create, what is sent is saved and the rest is
 * left empty. On a <strong>PATCH</strong>, only what is sent changes - leaving a field out means
 * "do not touch it", not "clear it".
 * <p>
 * What is validated is the shape of a value, not whether it is there: a pin code has to be six
 * digits <em>if</em> one is given, an email has to look like an email, and so on.
 */
public record VendorMasterRequest(

        @Size(max = 150)
        String supplierName,

        @Size(max = 50)
        String code,

        @Size(min = 1, max = 64)
        String vendorTypeUid,

        @Pattern(regexp = "^(?i)(IN_HOUSE|OUTSIDE)$", message = "must be IN_HOUSE or OUTSIDE")
        String supplierLocality,

        @Size(max = 50)
        String gstNumber,

        @Size(max = 20)
        String panNumber,

        Boolean status,

        @Size(max = 500)
        String addressLine1,

        @Size(max = 500)
        String addressLine2,

        @Size(max = 100)
        String city,

        @Pattern(regexp = "^[0-9]{6}$", message = "must be exactly 6 digits")
        String pinCode,

        @Size(max = 100)
        String state,

        @Size(max = 100)
        String contactPerson,

        @Pattern(regexp = "^[0-9+][0-9 -]{5,19}$",
                message = "must be 6 to 20 characters of digits, spaces, + or -")
        String mobile,

        @Email(message = "must be a valid email address")
        @Size(max = 128)
        String email,

        @Size(max = 20)
        String ifsc,

        @Size(max = 50)
        String accountNo,

        @Size(max = 150)
        String bankName,

        @Size(max = 150)
        String branch,

        @PositiveOrZero(message = "must be 0 or more")
        Integer paymentTermsDays
) {
}
