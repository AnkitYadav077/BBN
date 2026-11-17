package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Partial update of a production order's own fields. Only what is sent changes.
 * <p>
 * Neither the stage nor the lines are accepted here, and nor is the type. Which SKUs are being
 * given out, how many of each, at which stage, and whether material went out with them are all
 * what the balance and the stores were worked out from - so changing any of them means deleting
 * the order and cutting it again. That way the pieces are given back first and checked again.
 */
public record ProductionOrderUpdateRequest(

        @Size(min = 1, max = 64)
        String vendorUid,

        LocalDate poDate,

        LocalDate deliveryDate,

        @Size(min = 1, max = 64)
        String purchaseConcernUid,

        @Size(min = 1, max = 64)
        String deliverToUid,

        @Size(max = 500)
        String remarks
) {
}
