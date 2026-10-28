package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

public record SkuImageResponse(
        String uid,
        String skuUid,
        String itemCode,
        String originalFileName,
        String originalFormat,
        String convertedFileName,
        String convertedFormat,
        String imagePath,
        String imageUrl,
        Long originalSizeBytes,
        Long convertedSizeBytes,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
