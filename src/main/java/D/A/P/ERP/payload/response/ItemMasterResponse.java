package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ItemMasterResponse(
        Long id,
        String uid,
        String itemName,
        // each link comes back as its name, for showing, and its uid, for sending back
        String itemType,
        String itemTypeUid,
        String unit,
        String unitUid,
        String quality,
        String qualityUid,
        String size,
        String sizeUid,
        String color,
        String colorUid,
        BigDecimal defaultRate,
        BigDecimal unitWeight,
        boolean status,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
