package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * One SKU of an SR order, with every production stage it goes through and what each stage needs.
 */
public record ProductionPlanSkuResponse(
        String skuUid,
        String itemCode,
        String itemName,
        String barcodeNo,
        String colour,
        String size,
        String imagePath,
        String imageUrl,
        /** How many pieces the SR order was approved for, added up over its lines for this SKU. */
        BigDecimal orderQty,
        /** Which of the SKU's BOMs the figures are worked out from, as the order approved it. */
        String bomType,
        /** False when the SKU has no approved BOM, in which case every stage comes back with no materials. */
        boolean bomApproved,
        /** In the order the stages run in. */
        List<ProductionPlanStageResponse> pstages
) {
}
