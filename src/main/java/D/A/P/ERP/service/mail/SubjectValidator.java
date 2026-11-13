package D.A.P.ERP.service.mail;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The one rule that decides whether a mail is an order at all.
 * <p>
 * The subject has to carry {@code Reason: ORIGINAL}. That is a business rule, not a judgement
 * call, so it is decided here in plain Java and never asked of the model: a mail that fails it
 * is not sent for extraction at all. The point of that is cost and trust in equal measure - a
 * model asked "is this an order?" will sometimes say yes about a duplicate or a revision, and
 * the whole pipeline downstream would believe it.
 * <p>
 * What it accepts:
 * <pre>
 *   Order Confirmation - Reason: ORIGINAL      yes
 *   New Purchase Order - Reason: ORIGINAL - ABC yes
 *   PO Received | reason:original               yes  (case and spacing do not matter)
 *   Revised Order - Reason: CHANGE              no
 *   Order - Reason: DUPLICATE                   no
 *   Re: Reason: ORIGINALLY agreed               no   (ORIGINAL has to be the whole word)
 *   General Inquiry                             no
 * </pre>
 */
public final class SubjectValidator {

    /**
     * Spacing around the colon is free, case does not matter, and {@code \b} is what keeps
     * "ORIGINALLY" from passing as "ORIGINAL".
     */
    private static final Pattern ORIGINAL = Pattern.compile("reason\\s*:\\s*original\\b",
            Pattern.CASE_INSENSITIVE);

    /** The marker, spelled as people should write it, for error messages. */
    public static final String MARKER = "Reason: ORIGINAL";

    private SubjectValidator() {
    }

    public static boolean isOrderSubject(String subject) {
        if (subject == null || subject.isBlank()) {
            return false;
        }
        // every run of whitespace, including the non-breaking spaces mail clients slip in,
        // flattened to one plain space before the pattern is tried
        String normalised = subject.replace(' ', ' ')
                .replaceAll("\\s+", " ")
                .trim()
                .toLowerCase(Locale.ROOT);

        return ORIGINAL.matcher(normalised).find();
    }

    /** Why a mail was turned away, in words an admin reading the list will understand. */
    public static String rejectionReason(String subject) {
        return "Subject does not carry \"" + MARKER + "\", so this was not treated as an order: "
                + (subject == null || subject.isBlank() ? "(no subject)" : subject.trim());
    }
}
