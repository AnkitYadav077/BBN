package D.A.P.ERP.payload.response;

import java.math.BigDecimal;

public record BomYarnResponse(
        String uid,
        String yarn,
        String yarnUid,
        String yarnCode,
        BigDecimal qty,
        BigDecimal waste,
        String unit,
        String unitUid,
        String pstage,
        String pstageUid,
        String colour,
        String colourUid,
        boolean isDyeing,
        boolean isConing
) {
}
