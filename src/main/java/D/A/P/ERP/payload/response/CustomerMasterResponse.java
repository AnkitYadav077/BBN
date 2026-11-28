package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record CustomerMasterResponse(
        Long id,
        String uid,
        String customerName,
        String contactPerson,
        String phone,
        String email,
        String billingAddress,
        String billingCity,
        String billingState,
        String billingPin,
        String billingGstin,
        String deliveryAddress,
        String deliveryCity,
        String deliveryState,
        String deliveryPin,
        boolean status,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
