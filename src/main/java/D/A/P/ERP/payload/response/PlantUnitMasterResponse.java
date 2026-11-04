package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record PlantUnitMasterResponse(
        Long id,
        String uid,
        String plantUnitName,
        String addressLine1,
        String addressLine2,
        String city,
        String pinCode,
        String state,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
