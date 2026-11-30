package D.A.P.ERP.payload.response;

import java.time.LocalDate;

/**
 * One rent order in the bill screen's dropdown.
 *
 * @param lastBilledTo the last day already billed on this order; null before its first bill
 * @param nextFrom     the first day still to bill: the day after lastBilledTo, or the order date
 */
public record BillOrderResponse(
        String orderNo,
        String orderUid,
        String customer,
        LocalDate orderDate,
        LocalDate lastBilledTo,
        LocalDate nextFrom
) {
}
