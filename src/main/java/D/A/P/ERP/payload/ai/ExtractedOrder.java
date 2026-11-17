package D.A.P.ERP.payload.ai;

import java.util.Map;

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
        String notes,

        /**
         * How sure the reading was about each of the fields above, 0 to 100, keyed by the field
         * name.
         * <p>
         * A map rather than a record of its own, because every use of it walks the whole thing:
         * the ones scored low are written down and the rest are dropped. Naming each score in
         * Java would buy a compiler check on names the schema already fixes, at the cost of a
         * thirteen-way switch at the only place that reads them.
         *
         * @see D.A.P.ERP.service.mail.ai.ConfidenceFields which fields are scored, and why not
         * all of them
         */
        Map<String, Integer> confidence
) {

    public List<ExtractedOrderItem> itemsOrEmpty() {
        return items == null ? List.of() : items;
    }

    public List<String> conflictsOrEmpty() {
        return conflicts == null ? List.of() : conflicts;
    }

    /**
     * The score for one field, or null when the reading did not give one.
     * <p>
     * Null rather than a default, because there is no safe default to pick. Calling an unscored
     * field 100 would hide it from review; calling it 0 would flood the screen with fields
     * nothing is wrong with. Null means "not scored", and the ingest leaves it alone.
     */
    public Integer confidenceOf(String field) {
        return confidence == null ? null : confidence.get(field);
    }
}
