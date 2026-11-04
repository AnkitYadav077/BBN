package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record BuyerMasterCreateRequest(

        @NotBlank @Size(max = 150)
        String buyerName,

        /** Optional. Unique where it is given. */
        @Size(max = 50)
        String buyerCode,

        @Size(max = 500)
        String address,

        @Size(max = 100)
        String city,

        @Size(max = 100)
        String state,

        @Size(max = 20)
        String postalCode,

        @Size(max = 500)
        String deliveryAddress,

        @NotBlank @Size(max = 100)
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

        @Size(max = 50)
        String gstVatNo,

        @PositiveOrZero @Digits(integer = 16, fraction = 2)
        java.math.BigDecimal creditLimit,

        @NotBlank @Size(min = 1, max = 64)
        String currencyUid
) {
}
