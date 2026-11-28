package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * The total is the only thing that can be changed by hand; the rest follows from it.
 */
public record StockUpdateRequest(

        @NotNull @DecimalMin("0") @Digits(integer = 9, fraction = 3)
        BigDecimal totalQty
) {
}
