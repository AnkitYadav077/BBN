package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record SizeMasterResponse(
        Long id,
        String uid,
        String sizeName,
        String unit,
        String unitUid,
        BigDecimal length,
        BigDecimal width,
        BigDecimal height,
        boolean roundShape,
        BigDecimal shrinkPercent,
        BigDecimal sqMeter,
        BigDecimal sqFt,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
