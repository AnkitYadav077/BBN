package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;
import java.util.List;

public record BomResponse(
        Long id,
        String uid,
        String type,
        String sku,
        String skuUid,
        String styleName,
        String imagePath,
        String imageUrl,
        boolean status,
        String remarks,
        List<BomYarnResponse> yarns,
        List<BomSubItemResponse> subItems,
        List<BomAccessoryResponse> accessories,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
