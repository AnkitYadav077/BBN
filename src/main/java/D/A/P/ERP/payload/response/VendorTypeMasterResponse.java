package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record VendorTypeMasterResponse(
        Long id,
        String uid,
        String vendorTypeName,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
