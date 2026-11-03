package D.A.P.ERP.enums;

/**
 * Where a supplier sits relative to the factory.
 * <p>
 * {@code IN_HOUSE} is a department or unit of our own that supplies material; {@code OUTSIDE} is
 * a third party bought from. The distinction matters because an in-house supplier is not really
 * being purchased from, so the two are reported apart.
 */
public enum SupplierLocality {
    IN_HOUSE,
    OUTSIDE
}
