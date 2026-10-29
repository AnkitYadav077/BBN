package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record YarnGroupMasterResponse(
        Long id,
        String uid,
        String groupName,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
