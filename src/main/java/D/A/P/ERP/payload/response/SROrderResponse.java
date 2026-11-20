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

        /**
         * True when this order was made by approving a mail, false when a person typed it in.
         * Set once, at that approval, and never changed afterwards.
         */
        boolean isByMail,
        String buyer,
        String buyerUid,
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
