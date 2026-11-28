package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record StockResponse(
        Long id,
        String uid,
        // the item and what it links to, name for showing and uid for filtering; null when unset
        String item,
        String itemUid,
        boolean itemStatus,
        String itemType,
        String itemTypeUid,
        String size,
        String sizeUid,
        String quality,
        String qualityUid,
        String color,
        String colorUid,
        // UOM: the unit's code, e.g. "PC", with its name and uid
        String unitCode,
        String unit,
        String unitUid,
        // entered by hand
        BigDecimal totalQty,
        // worked out: totalQty - inUse
        BigDecimal inStock,
        // worked out: approved rent order qty not yet sent out
        BigDecimal reserved,
        // worked out: inStock - reserved
        BigDecimal available,
        // worked out: qty sent out by goods outward
        BigDecimal inUse,
        // true once the total has been changed by hand after it was entered
        boolean edited,
        LocalDateTime totalQtyEditedAt,
        // when anything on the row last changed - an edit or a reservation; the created date if never
        LocalDateTime lastUpdated,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
