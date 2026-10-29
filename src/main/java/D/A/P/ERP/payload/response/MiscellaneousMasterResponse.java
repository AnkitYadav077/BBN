package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record MiscellaneousMasterResponse(
        Long id,
        String uid,
        String itemName,
        String size,
        String sizeUid,
        String colour,
        String colourUid,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
