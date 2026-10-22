package D.A.P.ERP.payload.response;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record SROrderResponse(
        // the database id with SR- in front, e.g. SR-1
        String id,
        String uid,
        String buyer,
        String buyerUid,
        String currency,
        String currencyUid,
        String buyerOrderNo,
        LocalDate orderDate,
        LocalDate deliveryBy,
        LocalDate exFactory,
        String merchandiser,
        String merchandiserUid,
        String marketingHead,
        String marketingHeadUid,
        String productHead,
        String productHeadUid,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
