package D.A.P.ERP.enums;

/**
 * Where a mail has got to on its way to becoming an SR order.
 * <p>
 * Only {@link #APPROVED} means an SR order exists. Everything else is a mail sitting in the
 * queue, and nothing about it has touched the SR order tables.
 */
public enum MailOrderStatus {

    /** Fetched from Gmail and written down, not looked at yet. */
    RECEIVED,

    /**
     * The subject did not carry the agreed marker, so this is not an order and was never sent
     * for extraction. Kept all the same, so a mail that should have been an order and was not
     * marked as one can be found later.
     */
    NOT_AN_ORDER,

    /** Being read and extracted right now. */
    PROCESSING,

    /**
     * Extracted, but something is missing or does not match a master - no delivery date, a buyer
     * nobody recognises, two documents disagreeing. An admin has to look at it and fix it before
     * it can be approved.
     */
    NEEDS_REVIEW,

    /** Extracted, everything needed is there, waiting for an admin to approve it. */
    READY,

    /** An admin approved it and the SR order was created; {@code sr_order_id} says which. */
    APPROVED,

    /**
     * Something broke - the file would not open, the extraction call failed. The mail is kept
     * with the reason, and it can be run again.
     */
    FAILED
}
