package D.A.P.ERP.service.mail.parse;

import D.A.P.ERP.enums.OrderSourceType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Decides what a file is and hands it to the parser that reads that kind.
 * <p>
 * The decision is made on the file's extension, not on the type the mail claims. Mail software
 * is careless about types - plenty of it sends every attachment as
 * {@code application/octet-stream} - and the name the sender gave the file is the thing they
 * actually meant.
 * <p>
 * A format not listed here is not an order: a logo, a signature image, a calendar invite. Those
 * are recorded so an admin can see what came with the mail, and nothing is read out of them.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DocumentParsers {

    private static final Set<String> PDF = Set.of("pdf");
    private static final Set<String> EXCEL = Set.of("xls", "xlsx", "xlsm");
    private static final Set<String> WORD = Set.of("doc", "docx");

    private final PdfDocumentParser pdfDocumentParser;
    private final ExcelDocumentParser excelDocumentParser;
    private final WordDocumentParser wordDocumentParser;

    /**
     * Which of the three kinds of order document this file is, or empty when it is none of them.
     */
    public Optional<OrderSourceType> kindOf(String fileName) {
        String extension = extensionOf(fileName);
        if (PDF.contains(extension)) {
            return Optional.of(OrderSourceType.PDF);
        }
        if (EXCEL.contains(extension)) {
            return Optional.of(OrderSourceType.EXCEL);
        }
        if (WORD.contains(extension)) {
            return Optional.of(OrderSourceType.WORD);
        }
        return Optional.empty();
    }

    /**
     * Reads the file, whichever of the three it is. The text comes back normalised, so every
     * document reaching the extraction looks the same whatever it arrived as.
     */
    public DocumentText parse(OrderSourceType kind, byte[] bytes, String fileName) {
        DocumentText parsed = switch (kind) {
            case PDF -> pdfDocumentParser.parse(bytes, fileName);
            case EXCEL -> excelDocumentParser.parse(bytes, fileName);
            case WORD -> wordDocumentParser.parse(bytes, fileName);
            case EMAIL_BODY -> throw new IllegalArgumentException(
                    "A mail body is not a file; it is read by EmailBodyParser");
        };
        return parsed.hasText()
                ? DocumentText.of(OrderTextNormalizer.normalise(parsed.text()))
                : parsed;
    }

    /** Why a file was not read, said in a way that tells an admin it was on purpose. */
    public static String unsupportedReason(String fileName) {
        return "Not an order document (" + fileName + "); only PDF, Excel and Word files are read.";
    }

    static String extensionOf(String fileName) {
        if (!StringUtils.hasText(fileName)) {
            return "";
        }
        String extension = StringUtils.getFilenameExtension(fileName);
        return extension == null ? "" : extension.toLowerCase(Locale.ROOT);
    }
}
