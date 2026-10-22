package D.A.P.ERP.payload.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Partial update: only non-null fields are applied.
 */
public record SROrderUpdateRequest(

        @Size(min = 1, max = 64)
        String buyerUid,

        @Pattern(regexp = "^[A-Z]{3}$", message = "must be a 3-letter currency code like USD")
        String currency,

        @Size(min = 1, max = 100)
        String buyerOrderNo,

        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate orderDate,

        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate deliveryBy,

        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate exFactory,

        @Size(min = 1, max = 64)
        String merchandiserUid,

        @Size(min = 1, max = 64)
        String marketingHeadUid,

        @Size(min = 1, max = 64)
        String productHeadUid
) {
}
