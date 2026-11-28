package D.A.P.ERP.payload.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * One challan. The challan number is not sent: the server gives every challan its own.
 */
public record GoodsOutwardCreateRequest(

        // the approved rent order: its number, e.g. "SR-1", or its uid
        @NotBlank @Size(max = 64)
        String orderRef,

        @NotNull
        LocalDate challanDate,

        @Size(max = 20)
        String vehicleNo,

        @Size(max = 500)
        String remarks,

        // "sending now" per order line; a line sent as 0 is skipped, but at least one must be above 0
        @NotEmpty @Valid
        List<GoodsOutwardLineRequest> items
) {
}
