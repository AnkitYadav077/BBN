package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record LoomTypeMasterResponse(
        Long id,
        String uid,
        String loomTypeName,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
