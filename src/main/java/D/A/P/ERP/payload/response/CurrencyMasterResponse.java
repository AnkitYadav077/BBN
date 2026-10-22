package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record CurrencyMasterResponse(
        Long id,
        String uid,
        String currencyCode,
        String currencyName,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
