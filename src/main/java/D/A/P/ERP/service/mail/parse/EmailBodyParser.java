package D.A.P.ERP.service.mail.parse;

import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Turns a mail body into the text a person would have read.
 * <p>
 * The plain-text part is preferred when the mail has one - it is what the sender wrote, with no
 * markup to undo. Only when a mail is HTML and nothing else is the HTML taken apart.
 * <p>
 * Taking HTML apart is not the same as stripping tags. An order typed into a mail is normally a
 * table, so rows have to stay rows and cells have to stay separated, exactly as in the other
 * parsers; everything else - styling, tracking pixels, the signature's layout table - is noise
 * that only makes the document longer.
 */
@Slf4j
@Component
public class EmailBodyParser {

    public DocumentText parse(String plainBody, String htmlBody) {
        if (StringUtils.hasText(plainBody)) {
            return DocumentText.of(plainBody);
        }
        if (!StringUtils.hasText(htmlBody)) {
            return DocumentText.skipped("The mail has no body text.");
        }
        return DocumentText.of(fromHtml(htmlBody));
    }

    /**
     * Reads an HTML body as laid-out text: line breaks where the markup breaks lines, tabs
     * between cells, rows on their own lines.
     */
    public String fromHtml(String html) {
        Document document = Jsoup.parse(html);
        // keep what the markup is saying about layout instead of letting the printer tidy it away
        document.outputSettings().prettyPrint(false);
        document.select("script, style, head, noscript").remove();

        // the markup's own breaks, turned into real ones before the text is taken out
        document.select("br").after("\\n");
        document.select("p, div, tr, li, h1, h2, h3, h4, h5, h6, blockquote").after("\\n");
        document.select("td, th").after("\\t");

        // wholeText rather than text: text() flattens every run of whitespace, which would undo
        // the breaks and tabs just put in
        String text = document.wholeText()
                .replace("\\n", "\n")
                .replace("\\t", "\t");
        log.debug("HTML body read: characters={}", text.length());

        return text;
    }
}
