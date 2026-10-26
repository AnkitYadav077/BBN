package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record ColourMasterResponse(
        Long id,
        String uid,
        String colourName,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
