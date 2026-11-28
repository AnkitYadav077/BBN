package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ItemMasterCreateRequest(

        @NotBlank @Size(max = 150)
        String itemName,

        // the five links are chosen by uid, and all are optional
        @Size(min = 1, max = 64)
        String itemTypeUid,

        @Size(min = 1, max = 64)
        String unitUid,

        @Size(min = 1, max = 64)
        String qualityUid,

        @Size(min = 1, max = 64)
        String sizeUid,

        @Size(min = 1, max = 64)
        String colorUid,

        @DecimalMin("0") @Digits(integer = 10, fraction = 2)
        BigDecimal defaultRate,

        @DecimalMin("0") @Digits(integer = 9, fraction = 3)
        BigDecimal unitWeight,

        // optional; a new item is active unless sent as false
        Boolean status
) {
}
