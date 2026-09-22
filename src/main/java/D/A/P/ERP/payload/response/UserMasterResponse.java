package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record UserMasterResponse(
        Long id,
        String uid,
        String username,
        String email,
        String role,
        String roleUid,
        String unit,
        String department,
        String departmentUid,
        String phoneNo,
        String loginId,
        String createdByUid,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
