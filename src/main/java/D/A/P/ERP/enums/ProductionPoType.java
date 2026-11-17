package D.A.P.ERP.enums;

/**
 * How one production stage of a SKU is got done on a production purchase order.
 * <p>
 * It belongs to the order rather than to the SKU or the stage, because it is a decision taken
 * each time work is given out: the same weaving can be job worked this month, when the looms are
 * full, and bought the next.
 * <p>
 * The three differ in one thing that matters to the rest of the system - whether raw material
 * leaves our stores with the order:
 * <ul>
 *   <li>{@code JOB_WORK} - we send the material, the vendor does the work, we pay for the
 *       work. Raw material goes out.</li>
 *   <li>{@code PURCHASE} - we buy the finished stage outright and the vendor finds its own
 *       material. Nothing goes out.</li>
 *   <li>{@code PURCHASE_WITH_RAW_MATERIAL} - we buy the finished stage but supply some or all
 *       of what it is made from. Raw material goes out.</li>
 * </ul>
 * <p>
 * So {@link #sendsRawMaterial()} is the question the order actually asks, and it is asked here
 * rather than by a {@code switch} in three places that could drift apart.
 */
public enum ProductionPoType {

    JOB_WORK,
    PURCHASE,
    PURCHASE_WITH_RAW_MATERIAL;

    /**
     * Whether an order of this kind carries raw material out of our stores, which is what makes
     * it keep a copy of the SKU's BOM at that stage.
     */
    public boolean sendsRawMaterial() {
        return this != PURCHASE;
    }
}
