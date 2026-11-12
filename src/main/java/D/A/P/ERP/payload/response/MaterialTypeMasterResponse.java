package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record MaterialTypeMasterResponse(
        Long id,
        String uid,
        String materialTypeName,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
