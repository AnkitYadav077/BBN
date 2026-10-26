package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record BuyerMasterResponse(
        Long id,
        String uid,
        String buyerName,
        String buyerCode,
        String address,
        String city,
        String state,
        String postalCode,
        String deliveryAddress,
        String country,
        String contactPerson,
        String email,
        String buyingHouse,
        String bankName,
        String bankAddress,
        String paymentTerm,
        String ecgc,
        String gstVatNo,
        BigDecimal creditLimit,
        String currency,
        String currencyUid,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
