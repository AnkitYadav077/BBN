package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record ColorMasterResponse(
        Long id,
        String uid,
        String colorName,
        boolean status,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
