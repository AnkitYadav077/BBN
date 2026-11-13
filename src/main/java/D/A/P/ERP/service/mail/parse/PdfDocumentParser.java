package D.A.P.ERP.service.mail.parse;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

/**
 * Pulls the text out of a PDF order.
 * <p>
 * No OCR, deliberately. Every order we accept is a PDF with real text in it, and a scan without
 * any is sent for review instead. Running OCR over a scan and feeding the result to the model
 * would turn one uncertainty into two - a misread digit in a quantity looks exactly like a
 * correct one by the time it reaches the order.
 */
@Slf4j
@Component
public class PdfDocumentParser {

    public DocumentText parse(byte[] bytes, String fileName) {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            // read in the order things sit on the page rather than the order they happen to be
            // written in the file; a PDF written by a layout tool often has them shuffled, and a
            // table read out of order is worse than no table
            stripper.setSortByPosition(true);
            String text = stripper.getText(document);

            if (text == null || text.isBlank()) {
                return DocumentText.skipped("The PDF " + fileName + " has no text in it - it is a "
                        + "scan or a picture. This order has to be entered by hand; text is never "
                        + "guessed from an image.");
            }
            log.info("PDF read: file={}, pages={}, characters={}", fileName,
                    document.getNumberOfPages(), text.length());

            return DocumentText.of(text);
        } catch (InvalidPasswordException e) {
            return DocumentText.skipped("The PDF " + fileName + " is password protected, so it "
                    + "could not be opened.");
        } catch (Exception e) {
            log.warn("Could not read the PDF {}: {}", fileName, e.toString());
            return DocumentText.skipped("The PDF " + fileName + " could not be opened: "
                    + e.getMessage());
        }
    }
}
