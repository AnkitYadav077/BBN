package D.A.P.ERP.payload.response;

import java.math.BigDecimal;

public record BomAccessoryResponse(
        String uid,
        String accessories,
        String accessoriesUid,
        BigDecimal qty,
        BigDecimal waste,
        String unit,
        String unitUid,
        String pstage,
        String pstageUid
) {
}
