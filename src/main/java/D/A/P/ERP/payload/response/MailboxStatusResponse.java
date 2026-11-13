package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

/**
 * Whether orders are actually going to arrive by mail.
 * <p>
 * This exists because of one failure that nothing else would show. Gmail only promises to notify
 * us for seven days at a time; the watch is renewed long before that, but if renewing keeps
 * failing - a withdrawn consent, a permission someone removed from the Pub/Sub topic - the
 * mailbox simply goes quiet. <strong>A quiet mailbox looks exactly like a mailbox with no new
 * orders in it</strong>, so nobody would think to look.
 * <p>
 * Put {@code summary} on a screen somewhere. It is written to be read as it stands.
 */
public record MailboxStatusResponse(

        /** False when the pipeline is switched off entirely; nothing else here means much then. */
        boolean enabled,

        String emailAddress,

        /** True when mail will arrive: being watched, not expired, nothing failing. */
        boolean healthy,

        /** One sentence, meant to be shown as it is. */
        String summary,

        /** When Gmail stops notifying us unless it is renewed first. */
        LocalDateTime watchExpiry,

        /** Hours until that. Negative once it has passed. */
        Long hoursUntilExpiry,

        LocalDateTime lastWatchedAt,

        /**
         * When a notification last arrived. The plainest sign the whole chain works - Gmail,
         * the topic, the subscription and our webhook - because nothing else proves the last
         * hop.
         */
        LocalDateTime lastNotifiedAt,

        /** How far through the mailbox's history we have read. */
        Long lastHistoryId,

        /** Why the last renewal failed, or null when it worked. */
        String lastWatchError
) {
}
