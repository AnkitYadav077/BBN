package D.A.P.ERP.payload.response;

public record LoginResponse(
        String token,
        String tokenType,
        long expiresIn,
        UserMasterResponse user
) {
}
