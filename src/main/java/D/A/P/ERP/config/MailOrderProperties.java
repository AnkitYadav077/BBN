package D.A.P.ERP.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

/**
 * Everything the mail-to-SR-order pipeline needs to be told: which mailbox, which model, and
 * where the files go.
 * <p>
 * No secret has a default. The three Gmail values and the model key come from the environment,
 * and {@code enabled} is false unless a server says otherwise - so a developer running the app
 * on a laptop does not quietly start reading a live mailbox.
 */
@Validated
@ConfigurationProperties(prefix = "erp.mail-order")
public record MailOrderProperties(

        /*
         * Whether to connect to Gmail at all. Off by default: the rest of the ERP has to run on
         * a machine with no mail credentials, and the APIs for reading and approving what has
         * already been fetched keep working either way.
         */
        boolean enabled,

        @NotNull Gmail gmail,
        @NotNull Ai ai,

        /** The prefix order files are kept under, inside the same bucket as the SKU images. */
        @NotNull String attachmentDir,

        /** Bigger than this and the file is recorded but not stored or read. */
        @NotNull DataSize maxAttachmentSize
) {

    public record Gmail(

            /*
             * An OAuth client belonging to the account that owns the mailbox, plus a refresh
             * token obtained once by consenting as that account. A refresh token is used rather
             * than a service account because this reads one ordinary mailbox; a service account
             * would need domain-wide delegation, which is a far larger grant than one inbox.
             */
            String clientId,
            String clientSecret,
            String refreshToken,

            /** Which mailbox to read. "me" means whoever the refresh token belongs to. */
            @DefaultValue("me") String userId,

            /**
             * The Pub/Sub topic Gmail publishes to, in full:
             * {@code projects/<project>/topics/<topic>}. Gmail must have been given Publisher on
             * it, or the watch call fails.
             */
            String topicName,

            /**
             * A secret this app made up, which the push subscription has to send back in the
             * query string. The webhook is a public URL, so without this anyone could post a
             * notification to it and make us re-read history.
             */
            String pushToken,

            /**
             * Only mails matching this Gmail search are watched. Narrowing it here means Gmail
             * does the filtering and notifications for everything else never arrive.
             */
            @DefaultValue("") String labelFilter
    ) {
    }

    public record Ai(

            String apiKey,

            /**
             * Which model reads the orders. In the settings rather than the code because the day
             * a customer's layout defeats the usual model, the fix is to point this at a stronger
             * one and run the mail again - not to ship a release.
             */
            @DefaultValue("gpt-6.1-sol") String model,

            @Positive @DefaultValue("16000") int maxOutputTokens,

            /**
             * How much of a document is sent. A long document is not truncated silently: it is
             * sent for review instead, because half an order read confidently is worse than an
             * order nobody read.
             */
            @Positive @DefaultValue("400000") int maxCharacters,

            /**
             * A field the reading scored below this is written down for a person to check, and
             * says so on the mail. Everything at or above it is taken as read.
             * <p>
             * A setting rather than a constant because it is a judgement about how much review
             * is worth paying for, and that answer changes: raise it and more is checked by
             * hand, lower it and more goes through unseen. Ninety-five is deliberately strict -
             * it means anything the model was not plainly sure of gets looked at.
             */
            @Positive @DefaultValue("95") int confidenceThreshold
    ) {
    }
}
