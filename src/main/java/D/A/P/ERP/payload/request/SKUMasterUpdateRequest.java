package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Partial update: only non-null fields are applied.
 */
public record SKUMasterUpdateRequest(

        @Size(min = 1, max = 150)
        String styleName,

        @Size(min = 1, max = 100)
        String itemCode,

        @Size(min = 1, max = 64)
        String materialTypeUid,

        @Size(max = 150)
        String buyerSkuName,

        @Size(max = 100)
        String barcodeNo,

        @Size(min = 1, max = 64)
        String buyerUid,

        Boolean status,

        @Size(min = 1, max = 64)
        String sizeUid,

        @Size(min = 1, max = 64)
        String colourUid,

        @Size(min = 1, max = 64)
        String loomTypeUid,

        @Size(min = 1, max = 64)
        String shapeUid,

        @Size(max = 500)
        String composition,

        @PositiveOrZero @Digits(integer = 9, fraction = 3)
        BigDecimal gsm,

        @PositiveOrZero @Digits(integer = 9, fraction = 3)
        BigDecimal fgGsm,

        @PositiveOrZero @Digits(integer = 9, fraction = 3)
        BigDecimal weight,

        @PositiveOrZero @Digits(integer = 12, fraction = 6)
        BigDecimal blankAreaSqFt,

        @Size(min = 1, max = 64)
        String unitUid,

        @Size(max = 20)
        String hsnCode,

        @Size(max = 1000)
        String description
) {
}
