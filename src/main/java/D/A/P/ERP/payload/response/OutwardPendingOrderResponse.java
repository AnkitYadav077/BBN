package D.A.P.ERP.payload.response;

/**
 * One approved rent order that still has something left to send - just enough for the challan's
 * order dropdown. Its lines come from GET /api/v1/goods-outwards/orders/{ref} once one is picked.
 */
public record OutwardPendingOrderResponse(
        Long id,
        String uid,
        // e.g. "SR-1"
        String orderNo
) {
}
