package D.A.P.ERP.payload.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * A purchase order cut against one SR order, on one vendor.
 * <p>
 * It does not have to cover the whole requirement. Order some of the materials and leave the
 * rest, or order part of one and the rest later, or split one requirement across several
 * vendors by cutting several of these. What cannot be done is order more of anything than the
 * requirement has left.
 */
public record PurchaseOrderCreateRequest(

        @NotBlank @Size(min = 1, max = 64)
        String srOrderUid,

        @NotBlank @Size(min = 1, max = 64)
        String vendorUid,

        /** Saved exactly as given. Left out, the buyer's PO from the SR order is used. */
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
        String remarks,

        @NotEmpty(message = "at least one item is needed")
        @Valid
        List<PurchaseOrderItemRequest> items
) {
}
