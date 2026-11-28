package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record SizeMasterResponse(
        Long id,
        String uid,
        BigDecimal length,
        BigDecimal width,
        BigDecimal height,
        String unit,
        String unitUid,
        String sizeName,
        boolean status,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
