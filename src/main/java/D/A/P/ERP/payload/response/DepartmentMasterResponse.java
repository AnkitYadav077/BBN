package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record DepartmentMasterResponse(
        Long id,
        String uid,
        String departmentName,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
