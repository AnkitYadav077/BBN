package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record ShapeMasterResponse(
        Long id,
        String uid,
        String shapeName,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
