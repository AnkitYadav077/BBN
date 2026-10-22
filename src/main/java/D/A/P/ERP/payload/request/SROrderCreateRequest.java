package D.A.P.ERP.payload.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record SROrderCreateRequest(

        @NotBlank @Size(min = 1, max = 64)
        String buyerUid,

        @Pattern(regexp = "^[A-Z]{3}$", message = "must be a 3-letter currency code like USD")
        String currency,

        @NotBlank @Size(max = 100)
        String buyerOrderNo,

        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate orderDate,

        @NotNull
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
