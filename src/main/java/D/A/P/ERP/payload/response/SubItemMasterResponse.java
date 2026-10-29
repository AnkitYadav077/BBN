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
        String itemType,
        String itemTypeUid,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
