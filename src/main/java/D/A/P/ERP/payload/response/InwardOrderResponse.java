package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * A rent order as the return challan screen needs it: every line that has gone out, with how much
 * went out, how much came back on earlier return challans, and how much is still with the customer.
 * The three totals are the screen's footer.
 */
public record InwardOrderResponse(
        String orderNo,
        String orderUid,
        String customer,
        String customerUid,
        LocalDate orderDate,
        BigDecimal totalOut,
        BigDecimal returnedEarlier,
        BigDecimal withCustomer,
        List<Line> items
) {

    public record Line(
            // send this back as items[].lineUid
            String lineUid,
            String item,
            String itemUid,
            String size,
            String sizeUid,
            BigDecimal totalOut,
            BigDecimal returnedEarlier,
            BigDecimal withCustomer
    ) {
    }
}
