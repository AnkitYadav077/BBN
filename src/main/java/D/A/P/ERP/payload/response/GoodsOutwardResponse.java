package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record GoodsOutwardResponse(
        // e.g. "OUT-1"; given by the server, unique
        String challanNo,
        String uid,
        String orderNo,
        String orderUid,
        String customer,
        String customerUid,
        LocalDate challanDate,
        String vehicleNo,
        String remarks,
        BigDecimal totalQty,
        List<Line> items,
        String createdBy,
        LocalDateTime createdDate
) {

    public record Line(
            String uid,
            // the order line it was sent against
            String lineUid,
            String item,
            String itemUid,
            String size,
            BigDecimal qty
    ) {
    }
}
