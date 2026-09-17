package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record RoleMasterResponse(
        Long id,
        String uid,
        String roleName,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
