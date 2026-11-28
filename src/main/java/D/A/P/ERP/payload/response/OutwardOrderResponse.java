package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * An approved rent order as the challan screen needs it: every line with what was ordered, what
 * went out on earlier challans, and what is still to go.
 */
public record OutwardOrderResponse(
        String orderNo,
        String orderUid,
        String customer,
        String customerUid,
        LocalDate orderDate,
        BigDecimal remaining,
        List<Line> items
) {

    public record Line(
            // send this back as items[].lineUid
            String lineUid,
            String item,
            String itemUid,
            String size,
            String sizeUid,
            BigDecimal ordered,
            BigDecimal sentEarlier,
            BigDecimal remaining
    ) {
    }
}
