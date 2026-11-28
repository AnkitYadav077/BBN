package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Only the item and its total are sent; in stock, reserved, available and in use are worked out.
 */
public record StockCreateRequest(

        @NotBlank @Size(max = 64)
        String itemUid,

        @NotNull @DecimalMin("0") @Digits(integer = 9, fraction = 3)
        BigDecimal totalQty
) {
}
