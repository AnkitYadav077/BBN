package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record BuyerMasterResponse(
        Long id,
        String uid,
        String buyerName,
        String buyerCode,
        String address,
        String city,
        String country,
        String contactPerson,
        String email,
        String buyingHouse,
        String bankName,
        String bankAddress,
        String paymentTerm,
        String ecgc,
        String currency,
        String currencyUid,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
