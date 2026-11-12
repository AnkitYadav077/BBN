package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record SKUMasterResponse(
        Long id,
        String uid,
        String styleName,
        String itemCode,
        String materialType,
        String materialTypeUid,
        String buyerSkuName,
        String barcodeNo,
        String buyer,
        String buyerUid,
        boolean status,
        String size,
        String sizeUid,
        String colour,
        String colourUid,
        String loomType,
        String loomTypeUid,
        String shape,
        String shapeUid,
        String composition,
        BigDecimal gsm,
        BigDecimal fgGsm,
        BigDecimal weight,
        BigDecimal blankAreaSqFt,
        String unit,
        String unitUid,
        String hsnCode,
        String description,
        String imagePath,
        String imageUrl,
        List<SkuPstageResponse> pstages,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
