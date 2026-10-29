package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record YarnMasterResponse(
        Long id,
        String uid,
        String yarnName,
        String code,
        String colour,
        String colourUid,
        String unit,
        String unitUid,
        String yarnGroup,
        String yarnGroupUid,
        boolean status,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
