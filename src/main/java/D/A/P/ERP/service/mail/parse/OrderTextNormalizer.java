package D.A.P.ERP.service.mail.parse;

/**
 * Tidies extracted text without changing what it says.
 * <p>
 * Only whitespace is touched, and only the kind that carries no meaning: line endings are made
 * uniform, trailing spaces go, and a run of blank lines becomes one blank line. Spaces
 * <em>inside</em> a line are left exactly as they were, because in text pulled out of a PDF the
 * gaps between columns are the only thing holding the table together - collapsing them would
 * merge an item name into the quantity beside it.
 * <p>
 * Nothing is removed on the grounds of looking like a signature or a quoted reply. Those
 * guesses are cheap to make and expensive to get wrong: a trimmer that cuts one line too far
 * takes an order line with it, silently. The model is told to ignore them instead, and the full
 * text stays in the database for anyone checking afterwards.
 */
public final class OrderTextNormalizer {

    private OrderTextNormalizer() {
    }

    public static String normalise(String text) {
        if (text == null) {
            return null;
        }
        String normalised = text
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                // the spaces that are not spaces: mail clients and PDF writers are full of them,
                // and they break every comparison that follows
                .replace(' ', ' ')
                .replace(' ', ' ')
                .replace(' ', ' ')
                // zero-width characters, which are invisible and still count as text
                .replaceAll("[\\u200B-\\u200D\\uFEFF]", "")
                // trailing whitespace on each line
                .replaceAll("[ \\t]+\\n", "\n")
                // three or more blank lines say no more than one does
                .replaceAll("\\n{3,}", "\n\n");

        return normalised.strip();
    }

    /**
     * How long the text is, for deciding whether it fits in one extraction call.
     */
    public static int length(String text) {
        return text == null ? 0 : text.length();
    }
}
