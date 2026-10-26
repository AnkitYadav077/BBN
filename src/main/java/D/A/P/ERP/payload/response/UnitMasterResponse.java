package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record UnitMasterResponse(
        Long id,
        String uid,
        String unitName,
        BigDecimal metersPerUnit,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
