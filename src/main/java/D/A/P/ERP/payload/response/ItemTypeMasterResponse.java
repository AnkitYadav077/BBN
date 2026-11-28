package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record ItemTypeMasterResponse(
        Long id,
        String uid,
        String itemTypeName,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
