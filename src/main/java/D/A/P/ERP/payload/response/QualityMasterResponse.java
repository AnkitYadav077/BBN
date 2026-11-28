package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record QualityMasterResponse(
        Long id,
        String uid,
        String qualityName,
        boolean status,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
