package D.A.P.ERP.payload.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * A production order: one vendor, one stage, one way of getting the work done, and the SKUs
 * being given out at it.
 * <p>
 * One save is one order with one number, unlike a purchase order save, which splits into one
 * order per vendor. The difference is in the screen rather than in the idea: production work is
 * given out a vendor at a time, so the vendor sits on the request and not on the lines.
 * <p>
 * It does not have to cover every SKU, nor all of any one. Give out 40 of the 84 today and the
 * rest shows as 44 left tomorrow. What cannot be done is give out more of anything than the SR
 * order has left at that stage.
 */
public record ProductionOrderCreateRequest(

        LocalDate poDate,

        /** The vendor the work is given to. One order, one vendor. */
        @NotBlank @Size(min = 1, max = 64)
        String vendorUid,

        /** The production stage this order is for. One order, one stage. */
        @NotBlank @Size(min = 1, max = 64)
        String pstageUid,

        /**
         * {@code JOB_WORK}, {@code PURCHASE} or {@code PURCHASE_WITH_RAW_MATERIAL}, in any case.
         * <p>
         * The first and the last make the order carry the raw material going out with it, worked
         * out from each SKU's approved BOM at this stage. A straight purchase sends nothing.
         */
        @NotBlank
        @Pattern(regexp = "^(?i)(JOB_WORK|PURCHASE|PURCHASE_WITH_RAW_MATERIAL)$",
                message = "must be JOB_WORK, PURCHASE or PURCHASE_WITH_RAW_MATERIAL")
        String type,

        /** When the vendor is to deliver the finished stage back. */
        LocalDate deliveryDate,

        @Size(min = 1, max = 64)
        String purchaseConcernUid,

        @Size(min = 1, max = 64)
        String deliverToUid,

        @Size(max = 500)
        String remarks,

        @NotEmpty(message = "at least one item is needed")
        @Valid
        List<ProductionOrderItemRequest> items
) {
}
