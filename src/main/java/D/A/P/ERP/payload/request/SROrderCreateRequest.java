package D.A.P.ERP.payload.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record SROrderCreateRequest(

        @NotBlank @Size(min = 1, max = 64)
        String buyerUid,

        @Size(min = 1, max = 64)
        String currencyUid,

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
        String productHeadUid,

        // the lines of the order; leave it out or send [] for an order with no lines yet
        @Valid
        List<OrderedItemRequest> items
) {
}
