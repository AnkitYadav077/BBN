package D.A.P.ERP.payload.response;

import java.math.BigDecimal;

/**
 * Tab counts and column totals for the stock screen, over the same filters as the list (all but
 * {@code view}, since the counts are per view).
 */
public record StockSummaryResponse(
        Counts counts,
        // totals over the rows of the requested view
        Totals totals
) {

    // how many rows each tab would show
    public record Counts(long all, long available, long outOfStock, long reserved, long inUse) {
    }

    public record Totals(long items, BigDecimal totalQty, BigDecimal inStock, BigDecimal reserved,
                         BigDecimal available, BigDecimal inUse) {
    }
}
