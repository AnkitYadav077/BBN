package D.A.P.ERP.service.mail.parse;

import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;

/**
 * Pulls the text out of an Excel order, keeping the grid.
 * <p>
 * A spreadsheet order is a table, and a table read as a stream of words is not an order any more:
 * which quantity belongs to which item is carried entirely by the columns. So rows stay rows and
 * cells are separated by tabs, empty ones included, and every sheet is announced by name. What
 * comes out reads the way the sheet looks.
 * <p>
 * Handles both {@code .xls} and {@code .xlsx} - the factory decides from the bytes, not from the
 * file name, so a file named wrongly still opens.
 */
@Slf4j
@Component
public class ExcelDocumentParser {

    /** A sheet bigger than this is a report or an export, not an order. */
    private static final int MAX_ROWS_PER_SHEET = 5000;

    public DocumentText parse(byte[] bytes, String fileName) {
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            // shows each cell the way the sheet shows it: a date stays a date, and a quantity
            // keeps the decimals it was typed with instead of becoming 500.0
            DataFormatter formatter = new DataFormatter();
            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();

            StringBuilder out = new StringBuilder();
            for (int s = 0; s < workbook.getNumberOfSheets(); s++) {
                Sheet sheet = workbook.getSheetAt(s);
                if (sheet.getPhysicalNumberOfRows() == 0) {
                    continue;
                }
                out.append("=== Sheet: ").append(sheet.getSheetName()).append(" ===\n");
                appendRows(sheet, formatter, evaluator, out);
                out.append('\n');
            }

            String text = out.toString();
            if (text.isBlank()) {
                return DocumentText.skipped("The spreadsheet " + fileName + " is empty.");
            }
            log.info("Spreadsheet read: file={}, sheets={}, characters={}", fileName,
                    workbook.getNumberOfSheets(), text.length());

            return DocumentText.of(text);
        } catch (Exception e) {
            log.warn("Could not read the spreadsheet {}: {}", fileName, e.toString());
            return DocumentText.skipped("The spreadsheet " + fileName + " could not be opened: "
                    + e.getMessage());
        }
    }

    private static void appendRows(Sheet sheet, DataFormatter formatter, FormulaEvaluator evaluator,
                                   StringBuilder out) {
        int lastRow = Math.min(sheet.getLastRowNum(), MAX_ROWS_PER_SHEET);
        for (int r = sheet.getFirstRowNum(); r <= lastRow; r++) {
            Row row = sheet.getRow(r);
            if (row == null) {
                out.append('\n');
                continue;
            }
            StringBuilder line = new StringBuilder();
            // walk to the last cell rather than over the cells that exist, so a blank cell in the
            // middle still takes up its column and everything after it stays in the right one
            for (int c = 0; c < row.getLastCellNum(); c++) {
                if (c > 0) {
                    line.append('\t');
                }
                Cell cell = row.getCell(c);
                if (cell != null) {
                    line.append(value(cell, formatter, evaluator));
                }
            }
            // a row of nothing but tabs says no more than an empty line does
            out.append(line.toString().isBlank() ? "" : line).append('\n');
        }
    }

    private static String value(Cell cell, DataFormatter formatter, FormulaEvaluator evaluator) {
        try {
            return formatter.formatCellValue(cell, evaluator).replace('\t', ' ').replace('\n', ' ').trim();
        } catch (RuntimeException e) {
            // a formula pointing at another workbook cannot be worked out here; the text it was
            // last saved with is better than losing the cell
            return formatter.formatCellValue(cell).replace('\t', ' ').replace('\n', ' ').trim();
        }
    }
}
