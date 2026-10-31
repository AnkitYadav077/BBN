package D.A.P.ERP.payload.response;

import java.math.BigDecimal;

public record BomSubItemResponse(
        String uid,
        String subItem,
        String subItemUid,
        BigDecimal qty,
        BigDecimal waste,
        String unit,
        String unitUid,
        String pstage,
        String pstageUid
) {
}
