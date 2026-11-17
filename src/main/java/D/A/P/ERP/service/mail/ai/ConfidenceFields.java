package D.A.P.ERP.service.mail.ai;

import java.util.List;

/**
 * The fields the reading is asked to score itself on.
 * <p>
 * One list, read in three places that would otherwise drift apart: the schema asks for a score
 * per name here, the prompt is told to answer for each of them, and the ingest records the ones
 * that came back low. A name added to the schema and forgotten here would be scored and thrown
 * away; a name here and not in the schema would be recorded as nothing at all. Neither would
 * fail and neither would log.
 * <p>
 * Not everything is on it. The three head names are left off because a buyer's order does not
 * name our own staff, so a score for them says nothing. {@code remarks}, {@code evidence},
 * {@code notes} and {@code conflicts} are left off because they are prose - a person reads them
 * and judges them, and a number in front of them adds nothing to that.
 * <p>
 * What is on it is everything that becomes a field of the SR order: who it is for, which order
 * it is, when it is wanted, and what is on each line. Those are the ones that go wrong quietly.
 */
public final class ConfidenceFields {

    /** The order's own fields, in the order a screen would show them. */
    public static final List<String> ORDER = List.of(
            "buyerName", "buyerOrderNo", "currency", "orderDate", "deliveryBy", "exFactory");

    /** The fields of one line. */
    public static final List<String> ITEM = List.of(
            "itemCode", "itemName", "size", "colour", "unit", "qty", "rate");

    private ConfidenceFields() {
    }
}
