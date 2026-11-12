package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * One sub item's BOM: what the sub item is made of.
 * <p>
 * The line shapes are the same as a SKU's BOM, so the same screens can draw both.
 */
public record SubItemBomResponse(
        Long id,
        String uid,
        String subItem,
        String subItemUid,
        String colour,
        String size,
        String materialType,
        String unit,
        boolean status,
        String remarks,
        List<BomYarnResponse> yarns,
        List<BomSubItemResponse> subItems,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
