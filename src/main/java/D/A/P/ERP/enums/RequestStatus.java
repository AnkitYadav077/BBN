package D.A.P.ERP.enums;

/**
 * Where a rent order request stands. Only PENDING can change; the other three are final.
 */
public enum RequestStatus {
    // waiting for an ADMIN or SUPER_ADMIN
    PENDING,
    // applied to rent_order and rent_order_item
    APPROVED,
    // refused, with a reason; nothing was applied
    REJECTED,
    // withdrawn by whoever raised it before anyone decided; nothing was applied
    CANCELLED
}
