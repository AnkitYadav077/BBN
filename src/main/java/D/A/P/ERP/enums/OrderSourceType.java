package D.A.P.ERP.enums;

/**
 * Where in the mail the order was actually written.
 * <p>
 * An order typed into the mail itself is kept in the database and nowhere else. One that arrived
 * as a file is kept in the bucket as well, because the file is the document the buyer sent and
 * is what anyone arguing about the order later will want to see.
 */
public enum OrderSourceType {

    EMAIL_BODY,
    PDF,
    EXCEL,
    WORD
}
