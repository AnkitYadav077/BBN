package D.A.P.ERP.payload.response;

import D.A.P.ERP.enums.MailOrderStatus;
import D.A.P.ERP.enums.OrderSourceType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * An order mail as the approval screen shows it: the mail, what was read out of it, and what it
 * became.
 * <p>
 * Every field the buyer wrote appears twice - once as their words, once as the master it was
 * matched to. That is what the screen puts side by side, and it is the difference between an
 * admin seeing "ABC Textile → ABC Textiles Pvt Ltd" and having to take our answer on trust.
 * <p>
 * {@code bodyText} and {@code extractedJson} are filled in only when one mail is fetched on its
 * own. A list of fifty mails has no use for fifty mail bodies.
 */
public record MailOrderResponse(
        Long id,
        String uid,

        // ---------------------------------------------------------- the mail
        String gmailMessageId,
        String gmailThreadId,
        String subject,
        String fromAddress,
        String toAddress,
        LocalDateTime receivedDate,

        /** Where the order was found: the body, or one of the attached files. */
        OrderSourceType sourceType,

        MailOrderStatus status,

        /** Why the status is what it is, in words meant to be shown to the person approving. */
        String statusReason,

        // ---------------------------------------------------------- the order
        String buyerNameText,
        String buyer,
        String buyerUid,
        String currencyText,
        String currency,
        String currencyUid,
        String buyerOrderNo,
        LocalDate orderDate,
        LocalDate deliveryBy,
        LocalDate exFactory,
        String merchandiser,
        String merchandiserUid,
        String marketingHead,
        String marketingHeadUid,
        String productHead,
        String productHeadUid,

        List<MailOrderItemResponse> items,
        List<MailOrderAttachmentResponse> attachments,

        // ---------------------------------------------------------- what it became
        /** The SR order created from this mail, once it was approved. */
        String srNo,
        String srUid,

        // ---------------------------------------------------------- the reading itself
        /** The mail's own text. Only sent when one mail is fetched on its own. */
        String bodyText,

        /** Exactly what the reading returned, before any matching. Only on a single fetch. */
        String extractedJson,

        String aiModel,
        Long aiInputTokens,
        Long aiOutputTokens,
        LocalDateTime processedAt,

        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
