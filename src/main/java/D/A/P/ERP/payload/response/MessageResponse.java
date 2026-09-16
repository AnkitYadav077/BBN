package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record MessageResponse(
        int status,
        String message,
        LocalDateTime timestamp
) {

    public static MessageResponse of(int status, String message) {
        return new MessageResponse(status, message, LocalDateTime.now());
    }
}
