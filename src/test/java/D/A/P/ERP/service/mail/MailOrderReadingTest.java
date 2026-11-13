package D.A.P.ERP.service.mail;

import D.A.P.ERP.enums.OrderSourceType;
import D.A.P.ERP.service.mail.parse.DocumentParsers;
import D.A.P.ERP.service.mail.parse.DocumentText;
import D.A.P.ERP.service.mail.parse.EmailBodyParser;
import D.A.P.ERP.service.mail.parse.ExcelDocumentParser;
import D.A.P.ERP.service.mail.parse.OrderTextNormalizer;
import D.A.P.ERP.service.mail.parse.PdfDocumentParser;
import D.A.P.ERP.service.mail.parse.WordDocumentParser;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reading an order out of whatever it arrived in, before any of it reaches a model.
 * <p>
 * Nothing here needs a network, a mailbox or a key. The documents are built in the test and read
 * straight back, which is the point: the part of the pipeline that decides whether a mail is an
 * order, and the part that turns a file into text, are both ordinary code and are tested as
 * such. Only the reading of the text is a model's job.
 */
class MailOrderReadingTest {

    private final DocumentParsers parsers = new DocumentParsers(
            new PdfDocumentParser(), new ExcelDocumentParser(), new WordDocumentParser());
    private final EmailBodyParser bodyParser = new EmailBodyParser();

    // ---------------------------------------------------------------- the subject rule

    @Test
    void acceptsEverySubjectCarryingTheMarker() {
        assertThat(SubjectValidator.isOrderSubject("Order Confirmation - Reason: ORIGINAL")).isTrue();
        assertThat(SubjectValidator.isOrderSubject("New Purchase Order - Reason: ORIGINAL - ABC")).isTrue();
        assertThat(SubjectValidator.isOrderSubject("PO Received | Reason: ORIGINAL")).isTrue();
        // case and spacing are the sender's business, not ours
        assertThat(SubjectValidator.isOrderSubject("po received | reason:original")).isTrue();
        assertThat(SubjectValidator.isOrderSubject("Order  -  Reason :  Original")).isTrue();
        // a non-breaking space is still a space, however it was typed
        assertThat(SubjectValidator.isOrderSubject("Order - Reason: ORIGINAL")).isTrue();
    }

    @Test
    void turnsAwayEverythingElse() {
        assertThat(SubjectValidator.isOrderSubject("Order Confirmation - Reason: DUPLICATE")).isFalse();
        assertThat(SubjectValidator.isOrderSubject("Revised Order - Reason: CHANGE")).isFalse();
        assertThat(SubjectValidator.isOrderSubject("General Inquiry")).isFalse();
        assertThat(SubjectValidator.isOrderSubject("")).isFalse();
        assertThat(SubjectValidator.isOrderSubject(null)).isFalse();
    }

    @Test
    void doesNotLetOriginallyPassAsOriginal() {
        // the word has to be the whole word; "ORIGINALLY agreed" is a sentence, not the marker
        assertThat(SubjectValidator.isOrderSubject("Re: Reason: ORIGINALLY agreed terms")).isFalse();
    }

    @Test
    void saysWhichSubjectItTurnedAway() {
        String reason = SubjectValidator.rejectionReason("Order - Reason: DUPLICATE");

        assertThat(reason).contains(SubjectValidator.MARKER).contains("Reason: DUPLICATE");
    }

    // ---------------------------------------------------------------- which parser reads what

    @Test
    void picksTheParserFromTheFileName() {
        assertThat(parsers.kindOf("order.pdf")).contains(OrderSourceType.PDF);
        assertThat(parsers.kindOf("ORDER.PDF")).contains(OrderSourceType.PDF);
        assertThat(parsers.kindOf("order.xlsx")).contains(OrderSourceType.EXCEL);
        assertThat(parsers.kindOf("order.xls")).contains(OrderSourceType.EXCEL);
        assertThat(parsers.kindOf("order.docx")).contains(OrderSourceType.WORD);
        assertThat(parsers.kindOf("order.doc")).contains(OrderSourceType.WORD);
    }

    @Test
    void leavesAloneWhatCannotBeAnOrder() {
        // a signature image or a calendar invite is recorded and never opened
        assertThat(parsers.kindOf("signature.png")).isEmpty();
        assertThat(parsers.kindOf("invite.ics")).isEmpty();
        assertThat(parsers.kindOf("notes")).isEmpty();
        assertThat(parsers.kindOf(null)).isEmpty();
    }

    // ---------------------------------------------------------------- PDF

    @Test
    void readsAPdfOrder() {
        byte[] pdf = pdf("Purchase Order Number: PO-2026-101", "Buyer: ABC Textile",
                "ABC-101  Cotton Rug 4x6  500 PCS");

        DocumentText text = parsers.parse(OrderSourceType.PDF, pdf, "order.pdf");

        assertThat(text.hasText()).isTrue();
        assertThat(text.text()).contains("PO-2026-101").contains("ABC Textile").contains("500 PCS");
    }

    @Test
    void sendsAPdfWithNoTextForReviewInsteadOfGuessingAtIt() {
        // a scan is a picture of an order, and no OCR is used anywhere in this pipeline
        byte[] blank = pdf();

        DocumentText text = parsers.parse(OrderSourceType.PDF, blank, "scan.pdf");

        assertThat(text.hasText()).isFalse();
        assertThat(text.skippedReason()).contains("scan").contains("by hand");
    }

    @Test
    void saysSoWhenAPdfWillNotOpenAtAll() {
        DocumentText text = parsers.parse(OrderSourceType.PDF, "not a pdf".getBytes(), "broken.pdf");

        assertThat(text.hasText()).isFalse();
        assertThat(text.skippedReason()).contains("broken.pdf");
    }

    // ---------------------------------------------------------------- Excel

    @Test
    void keepsTheGridOfASpreadsheetOrder() {
        byte[] workbook = workbook("Order",
                List.of("Item Code", "Description", "Qty", "Unit"),
                List.of("ABC-101", "Cotton Rug 4x6", "500", "PCS"),
                List.of("ABC-102", "Jute Runner", "250", "PCS"));

        DocumentText text = parsers.parse(OrderSourceType.EXCEL, workbook, "order.xlsx");

        assertThat(text.hasText()).isTrue();
        // the sheet is announced, and each row keeps its columns, because which quantity belongs
        // to which item is carried entirely by the columns
        assertThat(text.text()).contains("=== Sheet: Order ===");
        assertThat(text.text()).contains("ABC-101\tCotton Rug 4x6\t500\tPCS");
        assertThat(text.text()).contains("ABC-102\tJute Runner\t250\tPCS");
    }

    @Test
    void keepsAnEmptyCellsColumnOpen() {
        // a blank in the middle must still take up its column, or everything after it shifts
        // left and the unit ends up read as the rate
        byte[] workbook = workbook("Order",
                List.of("Item Code", "Colour", "Qty"),
                List.of("ABC-101", "", "500"));

        DocumentText text = parsers.parse(OrderSourceType.EXCEL, workbook, "order.xlsx");

        assertThat(text.text()).contains("ABC-101\t\t500");
    }

    // ---------------------------------------------------------------- Word

    @Test
    void keepsTheTableOfAWordOrder() {
        byte[] docx = docx();

        DocumentText text = parsers.parse(OrderSourceType.WORD, docx, "order.docx");

        assertThat(text.hasText()).isTrue();
        assertThat(text.text()).contains("Purchase Order PO-2026-101");
        // the lines were in a table, and they still read as one
        assertThat(text.text()).contains("ABC-101\tCotton Rug 4x6\t500");
    }

    // ---------------------------------------------------------------- the mail body

    @Test
    void prefersThePlainTextBodyWhenThereIsOne() {
        DocumentText text = bodyParser.parse("Order No: PO-9", "<p>something else entirely</p>");

        assertThat(text.text()).isEqualTo("Order No: PO-9");
    }

    @Test
    void readsAnHtmlBodyAsItWouldHaveLooked() {
        String html = """
                <html><head><style>p{color:red}</style></head><body>
                <p>Dear Sir,</p>
                <table>
                  <tr><th>Item</th><th>Qty</th></tr>
                  <tr><td>ABC-101</td><td>500</td></tr>
                </table>
                <p>Regards</p>
                </body></html>
                """;

        String text = OrderTextNormalizer.normalise(bodyParser.parse(null, html).text());

        assertThat(text).contains("Dear Sir,");
        // the row is a row and the cells are still apart
        assertThat(text).contains("ABC-101\t500");
        // styling is not content
        assertThat(text).doesNotContain("color:red");
    }

    @Test
    void saysSoWhenAMailHasNoBodyAtAll() {
        DocumentText text = bodyParser.parse(null, null);

        assertThat(text.hasText()).isFalse();
        assertThat(text.skippedReason()).contains("no body");
    }

    // ---------------------------------------------------------------- tidying

    @Test
    void tidiesWhitespaceWithoutTouchingTheColumns() {
        String text = OrderTextNormalizer.normalise(
                "Order\r\n\r\n\r\n\r\nABC-101     Cotton Rug      500   \n\n\n");

        // line endings made uniform, trailing spaces gone, a run of blank lines down to one
        assertThat(text).isEqualTo("Order\n\nABC-101     Cotton Rug      500");
        // the gaps inside the line are untouched: in text pulled out of a PDF they are the only
        // thing holding the table together
        assertThat(text).contains("ABC-101     Cotton Rug      500");
    }

    @Test
    void removesTheCharactersThatAreInvisibleAndStillCount() {
        String text = OrderTextNormalizer.normalise("ABC​-101 Rug﻿");

        assertThat(text).isEqualTo("ABC-101 Rug");
    }

    // ---------------------------------------------------------------- building documents

    private static byte[] pdf(String... lines) {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            if (lines.length > 0) {
                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    content.beginText();
                    content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    content.setLeading(16f);
                    content.newLineAtOffset(50, 700);
                    for (String line : lines) {
                        content.showText(line);
                        content.newLine();
                    }
                    content.endText();
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Could not build the test PDF", e);
        }
    }

    @SafeVarargs
    private static byte[] workbook(String sheetName, List<String>... rows) {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            var sheet = workbook.createSheet(sheetName);
            for (int r = 0; r < rows.length; r++) {
                var row = sheet.createRow(r);
                List<String> values = rows[r];
                for (int c = 0; c < values.size(); c++) {
                    row.createCell(c).setCellValue(values.get(c));
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Could not build the test spreadsheet", e);
        }
    }

    private static byte[] docx() {
        try (XWPFDocument document = new XWPFDocument()) {
            document.createParagraph().createRun().setText("Purchase Order PO-2026-101");

            XWPFTable table = document.createTable(2, 3);
            table.getRow(0).getCell(0).setText("Item Code");
            table.getRow(0).getCell(1).setText("Description");
            table.getRow(0).getCell(2).setText("Qty");
            table.getRow(1).getCell(0).setText("ABC-101");
            table.getRow(1).getCell(1).setText("Cotton Rug 4x6");
            table.getRow(1).getCell(2).setText("500");

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Could not build the test Word file", e);
        }
    }
}
