package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record GoodsInwardLineRequest(

        // the order line's uid, items[].lineUid from GET /api/v1/goods-inwards/orders/{ref}
        @NotBlank @Size(max = 64)
        String lineUid,

        // "return qty"; cannot be more than what is still with the customer on the line
        @NotNull @DecimalMin("0") @Digits(integer = 9, fraction = 3)
        BigDecimal qty
) {
}
