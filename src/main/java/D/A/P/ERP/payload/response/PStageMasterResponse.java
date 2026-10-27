package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record PStageMasterResponse(
        Long id,
        String uid,
        String pstageName,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
