package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record PlantUnitMasterResponse(
        Long id,
        String uid,
        String plantUnitName,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
