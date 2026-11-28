package D.A.P.ERP.exception;

import lombok.Getter;

/**
 * One row of a bulk request failed. Carries the row number (1-based, as a person counts) and the
 * error the single API would have given; the handler answers with that error's status and message,
 * prefixed with the row, e.g. "Row 3: Color already exists with colorName: Red".
 * <p>
 * Thrown inside the bulk transaction, so nothing from the rows before it is kept either.
 */
@Getter
public class BulkRowException extends RuntimeException {

    private final int row;
    private final RuntimeException rowError;

    public BulkRowException(int row, RuntimeException rowError) {
        super("Row " + row + ": " + rowError.getMessage(), rowError);
        this.row = row;
        this.rowError = rowError;
    }
}
