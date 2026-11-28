package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record UnitMasterResponse(
        Long id,
        String uid,
        String unitName,
        String code,
        boolean status,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
