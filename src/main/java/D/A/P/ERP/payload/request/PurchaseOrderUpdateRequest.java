package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Partial update of a purchase order's own fields. Only what is sent changes.
 * <p>
 * The SR order and the lines are not accepted here. Which materials are being bought, and how
 * much of each, is what the balance is worked out from, so changing it means deleting the order
 * and cutting it again - that way the quantity is given back first and checked again.
 */
public record PurchaseOrderUpdateRequest(

        @Size(min = 1, max = 64)
        String vendorUid,

        @Size(max = 100)
        String poNo,

        LocalDate poDate,

        LocalDate deliveryStartDate,

        LocalDate deliveryEndDate,

        @Size(min = 1, max = 64)
        String purchaseConcernUid,

        @Size(min = 1, max = 64)
        String deliverToUid,

        @Size(max = 500)
        String remarks
) {
}
