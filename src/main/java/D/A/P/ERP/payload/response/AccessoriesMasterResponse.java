package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record AccessoriesMasterResponse(
        Long id,
        String uid,
        String accessoriesName,
        String size,
        String sizeUid,
        String quality,
        String qualityUid,
        String unit,
        String unitUid,
        boolean status,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
