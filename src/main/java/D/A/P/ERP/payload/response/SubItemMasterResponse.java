package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record SubItemMasterResponse(
        Long id,
        String uid,
        String itemName,
        String colour,
        String colourUid,
        String size,
        String sizeUid,
        String materialType,
        String materialTypeUid,
        String unit,
        String unitUid,
        boolean status,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
