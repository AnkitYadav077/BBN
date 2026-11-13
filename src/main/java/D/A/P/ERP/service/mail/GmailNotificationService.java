package D.A.P.ERP.service.mail;

import D.A.P.ERP.entity.GmailWatchState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

/**
 * What happens when Gmail says the mailbox has changed.
 * <p>
 * Nothing in here polls. Gmail publishes to a Pub/Sub topic the moment a mail arrives, Pub/Sub
 * pushes that to our webhook, and the webhook calls {@link #handleNotification}. The one thing
 * on a timer is the renewal of the subscription itself, because Google expires a watch after
 * seven days - that job does not read mail, it only says "keep telling us".
 * <p>
 * A notification does not carry the mail. It carries a history id, meaning "your mailbox has
 * moved on to here", so the work is to ask Gmail what happened between the last point we dealt
 * with and this one. That is why the pointer is kept in the database and not in memory: a
 * restart must not lose the place.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GmailNotificationService {

    private final GmailClient gmailClient;
    private final GmailWatchStateService watchStateService;
    private final MailOrderIngestService ingestService;

    /** What one run read. */
    public record SyncResult(int newMessages, int read, int failed) {
    }

    // ----------------------------------------------------------------- the subscription

    /**
     * Starts the watch when the app comes up, and catches up on anything that arrived while it
     * was down.
     * <p>
     * A failure here is logged and nothing more. The ERP has a great deal else to do, and
     * refusing to start because a mailbox is unreachable would take the whole of it offline over
     * one integration.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        if (!gmailClient.isEnabled()) {
            log.info("The order mailbox is switched off; no mail will be read");
            return;
        }
        try {
            renewWatch();
            SyncResult result = sync();
            log.info("Caught up at startup: newMessages={}, read={}, failed={}",
                    result.newMessages(), result.read(), result.failed());
        } catch (RuntimeException e) {
            log.error("Could not start watching the order mailbox: {}", e.getMessage(), e);
        }
    }

    /**
     * Renews the watch daily.
     * <p>
     * A watch lasts seven days, so daily is six spare days of retries. That margin is the whole
     * point: a renewal that fails silently means a mailbox that stops notifying us, and a
     * mailbox that has gone quiet looks exactly like a mailbox with no new orders.
     */
    @Scheduled(cron = "${erp.mail-order.watch-renewal-cron:0 15 3 * * *}")
    public void renewWatchDaily() {
        if (!gmailClient.isEnabled()) {
            return;
        }
        try {
            renewWatch();
        } catch (RuntimeException e) {
            log.error("Could not renew the Gmail watch; it expires at {}. Mail will stop arriving "
                    + "when it does. {}", expiry().orElse(null), e.getMessage(), e);
        }
    }

    private void renewWatch() {
        String mailbox = gmailClient.mailboxAddress();
        GmailClient.WatchResult result = gmailClient.watch();
        watchStateService.recordWatch(mailbox, result.historyId(), result.expiry());
    }

    private Optional<java.time.LocalDateTime> expiry() {
        try {
            return watchStateService.find(gmailClient.mailboxAddress())
                    .map(GmailWatchState::getWatchExpiry);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    // ----------------------------------------------------------------- a notification arrives

    /**
     * Deals with one push from Pub/Sub, after the webhook has already answered it.
     * <p>
     * Run on another thread on purpose. Pub/Sub re-delivers anything not acknowledged quickly,
     * and reading a mail means opening a PDF and asking a model to read it - far longer than any
     * acknowledgement deadline. So the webhook says yes at once and the work happens here.
     */
    @Async("mailOrderExecutor")
    public void handleNotification(String emailAddress, Long historyId) {
        log.info("Gmail says the mailbox changed: mailbox={}, historyId={}", emailAddress, historyId);
        watchStateService.recordNotified(emailAddress);
        try {
            sync(emailAddress, historyId);
        } catch (RuntimeException e) {
            log.error("Could not read what changed in {}: {}", emailAddress, e.getMessage(), e);
        }
    }

    /**
     * Reads anything that has arrived since the last point we dealt with. Used at startup and
     * behind the manual sync button.
     */
    public SyncResult sync() {
        return sync(gmailClient.mailboxAddress(), null);
    }

    private SyncResult sync(String mailbox, Long notifiedHistoryId) {
        Optional<GmailWatchState> state = watchStateService.find(mailbox);
        if (state.isEmpty() || state.get().getLastHistoryId() == null) {
            // nothing to read from: the watch was only just set up, and its history id is the
            // starting line, not a backlog
            log.info("No history to read from for {} yet; starting from the next mail", mailbox);
            return new SyncResult(0, 0, 0);
        }
        long from = state.get().getLastHistoryId();

        Set<String> messageIds = new LinkedHashSet<>(gmailClient.messageIdsSince(from));
        int read = 0;
        int failed = 0;
        for (String messageId : messageIds) {
            try {
                ingestService.ingestMessage(messageId);
                read++;
            } catch (RuntimeException e) {
                // the mail produced no row at all, so the pointer must not move past it
                failed++;
                log.error("Could not read Gmail message {}: {}", messageId, e.getMessage(), e);
            }
        }

        if (failed == 0) {
            // Moved on only when every mail in the batch ended up written down - as an order, as
            // not an order, or as failed. One that threw before any of those left no trace, and
            // moving past it would lose it for good; leaving the pointer makes the next
            // notification read this stretch again, and the mails already written are skipped by
            // their Gmail id.
            watchStateService.advanceTo(mailbox, higher(notifiedHistoryId, latestHistoryId()));
        } else {
            log.warn("Leaving the history pointer at {} because {} mail(s) could not be read; "
                    + "they will be tried again", from, failed);
        }
        return new SyncResult(messageIds.size(), read, failed);
    }

    private Long latestHistoryId() {
        try {
            return gmailClient.currentHistoryId();
        } catch (RuntimeException e) {
            log.warn("Could not read where the mailbox stands: {}", e.getMessage());
            return null;
        }
    }

    private static Long higher(Long a, Long b) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        return Math.max(a, b);
    }
}
