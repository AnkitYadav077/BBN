package D.A.P.ERP.payload.response;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record SROrderResponse(
        Long id,
        // the internal order number with SR- in front, e.g. SR-1
        String ion,
        String uid,
        boolean isApprove,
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
        List<OrderedItemResponse> items,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
