package D.A.P.ERP.service.mail.parse;

import lombok.extern.slf4j.Slf4j;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.util.Locale;

/**
 * Pulls the text out of a Word order, keeping its tables as tables.
 * <p>
 * Orders written in Word almost always put the line items in a table, so the body is walked
 * element by element rather than asked for its text in one go: a paragraph comes out as a line,
 * and a table row comes out as tab-separated cells. Word's own extractor returns the cells run
 * together, which reads as one long sentence of item names and numbers that nothing can take
 * apart again.
 * <p>
 * Both shapes are handled - {@code .docx}, and the old binary {@code .doc} that older offices
 * still send.
 */
@Slf4j
@Component
public class WordDocumentParser {

    public DocumentText parse(byte[] bytes, String fileName) {
        boolean legacy = fileName != null && fileName.toLowerCase(Locale.ROOT).endsWith(".doc");
        try {
            String text = legacy ? readDoc(bytes) : readDocx(bytes);
            if (text == null || text.isBlank()) {
                return DocumentText.skipped("The Word file " + fileName + " has no text in it.");
            }
            log.info("Word file read: file={}, characters={}", fileName, text.length());

            return DocumentText.of(text);
        } catch (Exception e) {
            log.warn("Could not read the Word file {}: {}", fileName, e.toString());
            return DocumentText.skipped("The Word file " + fileName + " could not be opened: "
                    + e.getMessage());
        }
    }

    private static String readDocx(byte[] bytes) throws Exception {
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            StringBuilder out = new StringBuilder();
            // in document order, so a table stays where it was written in relation to the
            // paragraphs around it - "the items below" has to still be above the items
            for (IBodyElement element : document.getBodyElements()) {
                if (element instanceof XWPFParagraph paragraph) {
                    out.append(paragraph.getText()).append('\n');
                } else if (element instanceof XWPFTable table) {
                    appendTable(table, out);
                }
            }
            return out.toString();
        }
    }

    private static void appendTable(XWPFTable table, StringBuilder out) {
        for (XWPFTableRow row : table.getRows()) {
            StringBuilder line = new StringBuilder();
            for (int c = 0; c < row.getTableCells().size(); c++) {
                if (c > 0) {
                    line.append('\t');
                }
                XWPFTableCell cell = row.getTableCells().get(c);
                // a cell can hold several paragraphs; they are one cell, so they join with a
                // space rather than becoming separate rows
                line.append(cell.getText().replace('\t', ' ').replace('\n', ' ').trim());
            }
            out.append(line).append('\n');
        }
        out.append('\n');
    }

    private static String readDoc(byte[] bytes) throws Exception {
        try (HWPFDocument document = new HWPFDocument(new ByteArrayInputStream(bytes));
             WordExtractor extractor = new WordExtractor(document)) {
            // the old format has no table structure worth walking; its cells are already
            // separated in the text stream
            return String.join("\n", extractor.getParagraphText());
        }
    }
}
