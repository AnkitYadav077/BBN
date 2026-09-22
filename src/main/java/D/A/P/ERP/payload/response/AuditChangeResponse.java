package D.A.P.ERP.payload.response;

public record AuditChangeResponse(
        String field,
        String oldValue,
        String newValue
) {
}
