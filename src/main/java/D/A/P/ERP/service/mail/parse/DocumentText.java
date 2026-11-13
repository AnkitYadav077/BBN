package D.A.P.ERP.service.mail.parse;

import org.springframework.util.StringUtils;

/**
 * What came out of one document: either its text, or the reason there is none.
 * <p>
 * A parser never throws for a document it simply cannot read. A password-protected PDF, a scan
 * with no text layer and a file in a format we do not handle are all ordinary things for a buyer
 * to send, and each has to end up in front of a person with an explanation rather than stopping
 * the mail from being recorded at all.
 */
public record DocumentText(String text, String skippedReason) {

    public static DocumentText of(String text) {
        return new DocumentText(text, null);
    }

    public static DocumentText skipped(String reason) {
        return new DocumentText(null, reason);
    }

    public boolean hasText() {
        return StringUtils.hasText(text);
    }
}
