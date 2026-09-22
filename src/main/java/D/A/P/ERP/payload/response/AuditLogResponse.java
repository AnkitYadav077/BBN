package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;
import java.util.List;

public record AuditLogResponse(
        String uid,
        String entityType,
        String entityUid,
        String entityName,
        String action,
        String status,
        List<AuditChangeResponse> changes,
        String performedByUid,
        String performedByName,
        String performedByLoginId,
        LocalDateTime performedAt
) {
}
