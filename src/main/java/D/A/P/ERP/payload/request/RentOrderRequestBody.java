package D.A.P.ERP.payload.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * The whole rent order as it should be, sent for approval. The same body asks for a new order
 * and for a change to an approved one: for a change, send the order complete - every line it
 * should have afterwards. A line that keeps an approved line carries that line's uid in
 * {@code lineUid}; a line without one is added; an approved line left out is removed.
 */
public record RentOrderRequestBody(

        @NotBlank @Size(max = 64)
        String customerUid,

        @NotNull @Min(1) @Max(3650)
        Integer estimatedDays,

        // optional; today when left out
        LocalDate orderDate,

        // optional; usually filled in later, when the goods come back
        LocalDate returnDate,

        @NotEmpty @Valid
        List<RentOrderRequestLine> items
) {
}
