package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record DepartmentMasterResponse(
        Long id,
        String uid,
        String departmentName,
        String plantUnit,
        String plantUnitUid,
        String head,
        String headUid,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
