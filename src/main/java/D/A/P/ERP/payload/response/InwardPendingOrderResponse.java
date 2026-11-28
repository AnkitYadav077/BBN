package D.A.P.ERP.payload.response;

/**
 * One rent order with material still out with the customer - just enough for the return challan's
 * order dropdown. Its lines come from GET /api/v1/goods-inwards/orders/{ref} once one is picked.
 */
public record InwardPendingOrderResponse(
        Long id,
        String uid,
        // e.g. "SR-1"
        String orderNo
) {
}
