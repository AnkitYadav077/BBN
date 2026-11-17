package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One SR order in the list a buyer's name brings up, with just enough on it to choose one and to
 * fill the dates the production screen shows beside the choice.
 * <p>
 * Only orders that have ever been approved are listed, the same rule material requirements
 * follow: an order still waiting for approval is not being made yet, so no work can be given out
 * for it.
 */
public record ProductionSrOptionResponse(
        String uid,
        /** SR-4, not the bare number. */
        String srNo,
        String buyerOrderNo,
        LocalDate orderDate,
        /** Shown under the form as "Ex-factory 26 Oct 2026". */
        LocalDate exFactory,
        LocalDate deliveryBy,
        /** How many different SKUs the approved order covers. */
        int styles,
        /** Every approved line's quantity added up. */
        BigDecimal orderQty
) {
}
