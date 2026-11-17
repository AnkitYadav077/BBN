package D.A.P.ERP.payload.response;

/**
 * One field the reading was not sure about, for the screen to highlight.
 * <p>
 * Only fields scored <strong>below</strong> the threshold are here - by default under 95. A
 * field read with certainty is not in this list, and an empty list means nothing on the mail
 * needs a second look.
 */
public record MailOrderFieldConfidenceResponse(

        /**
         * The field's name as the API spells it elsewhere in this response: {@code buyerName},
         * {@code deliveryBy}, {@code qty}. Match it against the input of the same name and
         * highlight that one.
         */
        String field,

        /**
         * Which line it is on, counting from 1, or null when it is one of the order's own
         * fields. A line number here is the same {@code lineOrder} the items carry.
         */
        Integer line,

        /** What was read, so the list can be shown on its own without hunting for the field. */
        String value,

        /** 0 to 100. How sure the reading was. */
        int confidence
) {
}
