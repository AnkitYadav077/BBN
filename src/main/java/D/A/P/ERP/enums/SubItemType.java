package D.A.P.ERP.enums;

/**
 * How a sub item comes to exist on one purchase order: bought ready made, or made to order by
 * someone else out of material we send them.
 * <p>
 * It belongs to the order rather than to the sub item master because it is a decision taken each
 * time something is bought - the same panel can be job worked this month, when the shop is full,
 * and bought the next.
 * <p>
 * {@code JOB_WORK} is the one with more to it: the order then also carries the raw material
 * being sent out, worked out from the sub item's own BOM.
 */
public enum SubItemType {
    JOB_WORK,
    PURCHASE
}
