package D.A.P.ERP.payload.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * The one shape every order comes back in, whatever shape it arrived in.
 * <p>
 * It mirrors the SR order create payload deliberately, field for field. Customers write their
 * orders however they like - one calls it "Order No", the next "Purchase Order Number", a third
 * puts it in a spreadsheet column - and all of that variety is absorbed here. Everything
 * downstream deals with one shape.
 * <p>
 * The names are the buyer's words, not our master records: an order says "ABC Textile", not a
 * uid. Matching those words to a buyer or a SKU happens afterwards, in Java, against the
 * masters - never by the model, which has never seen them.
 * <p>
 * Every field can be null, and that is the point. A field the order does not mention comes back
 * null rather than filled in with something plausible.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ExtractedOrder(

        /** The buyer, as the order names them. */
        String buyerName,

        /** The buyer's own order number: "Order No", "PO Number", "Purchase Order Number". */
        String buyerOrderNo,

        /** "USD", "INR", "EUR" ... as written. */
        String currency,

        /** yyyy-MM-dd, or null when the order does not say or the date could be read two ways. */
        String orderDate,

        String deliveryBy,

        String exFactory,

        /*
         * Our own staff, who a buyer's order does not name. They are here because the shape
         * mirrors the SR order exactly, and on the rare occasion a mail does say "Attn: ..." it
         * is worth catching. Normally all three are null and an admin sets them before approving.
         */
        String merchandiserName,

        String marketingHeadName,

        String productHeadName,

        /** Every line of the order. Never shortened, never merged. */
        List<ExtractedOrderItem> items,

        /**
         * Anything the order says twice and differently - a total that does not match the lines,
         * a date in the body that disagrees with the one in the PDF. Filled in rather than
         * resolved, because picking one of two contradictory numbers is exactly the decision a
         * person has to make.
         */
        List<String> conflicts,

        /** Anything else worth telling the admin who will approve this. */
        String notes
) {

    public List<ExtractedOrderItem> itemsOrEmpty() {
        return items == null ? List.of() : items;
    }

    public List<String> conflictsOrEmpty() {
        return conflicts == null ? List.of() : conflicts;
    }
}
