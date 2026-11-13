package D.A.P.ERP.payload.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Corrections an admin makes to an order read out of a mail, before approving it.
 * <p>
 * Every field is optional and only what is sent is changed, so the screen can save one field
 * without having to send back the rest of the order.
 * <p>
 * What is <em>not</em> here is as deliberate as what is: the subject, the sender, the mail's own
 * text and the extracted JSON cannot be edited. They are the record of what arrived, and an
 * order that was read wrong has to stay checkable against the thing it was read from.
 */
public record MailOrderUpdateRequest(

        /** The buyer this order is really for, when the name in the mail matched none. */
        @Size(min = 1, max = 64)
        String buyerUid,

        @Size(min = 1, max = 64)
        String currencyUid,

        @Size(max = 100)
        String buyerOrderNo,

        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate orderDate,

        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate deliveryBy,

        @JsonFormat(pattern = "yyyy-MM-dd")
        LocalDate exFactory,

        // our own people, who a buyer's mail never names
        @Size(min = 1, max = 64)
        String merchandiserUid,

        @Size(min = 1, max = 64)
        String marketingHeadUid,

        @Size(min = 1, max = 64)
        String productHeadUid
) {
}
