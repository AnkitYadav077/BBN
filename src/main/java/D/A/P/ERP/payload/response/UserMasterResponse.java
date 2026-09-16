package D.A.P.ERP.payload.response;

import D.A.P.ERP.enums.Role;

import java.time.LocalDateTime;

public record UserMasterResponse(
        Long id,
        String uid,
        String username,
        String email,
        Role role,
        String unit,
        String department,
        String phoneNo,
        String loginId,
        String createdByAdminUid,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
