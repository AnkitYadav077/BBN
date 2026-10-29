package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record YarnMasterResponse(
        Long id,
        String uid,
        String yarnName,
        String colour,
        String colourUid,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
