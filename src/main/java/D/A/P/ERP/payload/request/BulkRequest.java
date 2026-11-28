package D.A.P.ERP.payload.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * The body of a bulk create or bulk update: the rows, each exactly what the single API takes.
 * Every row is validated as the single API would validate it; a bad field comes back as e.g.
 * {@code items[2].colorName}.
 */
public record BulkRequest<T>(

        @NotEmpty @Size(max = 500)
        List<@NotNull @Valid T> items
) {
}
