package D.A.P.ERP.payload.response;

import java.math.BigDecimal;

public record OrderedItemResponse(
        String uid,
        String sku,
        String skuUid,
        String styleName,
        String imagePath,
        String imageUrl,
        BigDecimal qty,
        BigDecimal rate,
        String prodHead,
        String prodHeadUid,
        BigDecimal orderPercent,
        BigDecimal prodPercent,
        String remarks,
        String bomType
) {
}
