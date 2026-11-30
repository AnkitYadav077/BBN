package D.A.P.ERP.enums;

/**
 * How a bill's discount was given. The value the user typed is kept as it was; the rupees it comes
 * to are worked out and kept beside it.
 */
public enum DiscountType {
    // the value is a percentage of the rental charges, 0 to 100
    PERCENT,
    // the value is rupees off the rental charges, up to the rental charges
    AMOUNT
}
