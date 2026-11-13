package D.A.P.ERP.service.mail;

import D.A.P.ERP.entity.GmailWatchState;
import D.A.P.ERP.payload.response.MailboxStatusResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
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

    /** How much of the seven days to leave in hand. Renewing early costs one API call. */
    private static final Duration RENEW_WITH_THIS_MUCH_LEFT = Duration.ofDays(3);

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
            tryRenew(watchStateService.current().orElse(null));
            SyncResult result = sync();
            log.info("Caught up at startup: newMessages={}, read={}, failed={}",
                    result.newMessages(), result.read(), result.failed());
        } catch (RuntimeException e) {
            log.error("Could not start watching the order mailbox: {}", e.getMessage(), e);
        }
    }

    /**
     * Renews the watch with three days to spare, and keeps trying every hour until it works.
     * <p>
     * Google expires a watch seven days after it is set, so renewing on a timer is not optional
     * and the only question is how much room to leave. Checking hourly and renewing once there
     * are fewer than three days left gives roughly seventy attempts between the first one that
     * could have worked and the hour mail would actually stop arriving.
     * <p>
     * That margin is the whole point. A renewal that fails and is not noticed leaves a mailbox
     * nobody is being told about, and <strong>a quiet mailbox looks exactly like a mailbox with
     * no new orders in it</strong>. Which is why a failure is written onto the row as well as
     * logged: a log nobody reads is not a warning.
     * <p>
     * Renewing early costs nothing. The call just resets the seven days.
     */
    @Scheduled(cron = "${erp.mail-order.watch-check-cron:0 5 * * * *}")
    public void keepTheWatchAlive() {
        if (!gmailClient.isEnabled()) {
            return;
        }
        GmailWatchState state = watchStateService.current().orElse(null);
        if (needsRenewing(state)) {
            tryRenew(state);
        }
    }

    /**
     * Whether to renew now.
     * <p>
     * All three cases err towards renewing, because renewing when it was not needed costs one
     * API call, and not renewing when it was needed costs every order that arrives afterwards.
     */
    // package-private so the margin it encodes can be tested without a mailbox
    static boolean needsRenewing(GmailWatchState state) {
        if (state == null || state.getWatchExpiry() == null) {
            return true;
        }
        if (state.getLastWatchError() != null) {
            // the last attempt failed, so try again within the hour rather than tomorrow
            return true;
        }
        return state.getWatchExpiry().isBefore(LocalDateTime.now().plus(RENEW_WITH_THIS_MUCH_LEFT));
    }

    /**
     * Renews, and if it cannot, says so in a way that matches how much trouble we are in: a
     * failure with days in hand is a warning, one with the expiry in sight is an error naming
     * the hour mail stops arriving.
     */
    private void tryRenew(GmailWatchState state) {
        try {
            String mailbox = gmailClient.mailboxAddress();
            GmailClient.WatchResult result = gmailClient.watch();
            watchStateService.recordWatch(mailbox, result.historyId(), result.expiry());
        } catch (RuntimeException e) {
            LocalDateTime expiry = state == null ? null : state.getWatchExpiry();
            if (state != null && state.getEmailAddress() != null) {
                watchStateService.recordWatchFailure(state.getEmailAddress(), e.getMessage());
            }
            if (expiry == null || expiry.isBefore(LocalDateTime.now().plusDays(1))) {
                log.error("Could not renew the Gmail watch, and it expires at {}. Mail stops "
                        + "arriving then. {}", expiry, e.getMessage(), e);
            } else {
                log.warn("Could not renew the Gmail watch; it still runs until {}, and this will "
                        + "be tried again within the hour. {}", expiry, e.getMessage());
            }
        }
    }

    // ----------------------------------------------------------------- is it alright?

    /**
     * Whether mail is actually going to arrive.
     * <p>
     * Answered from the row and never by calling Google, because the thing this question gets
     * asked about is Google not being reachable.
     */
    public MailboxStatusResponse mailboxStatus() {
        GmailWatchState state = watchStateService.current().orElse(null);

        if (!gmailClient.isEnabled()) {
            return new MailboxStatusResponse(false, state == null ? null : state.getEmailAddress(),
                    false, "The order mailbox is switched off, so no mail is being read. Set "
                    + "erp.mail-order.enabled=true and the Gmail settings to turn it on.",
                    null, null, null, null, null, null);
        }
        if (state == null) {
            return new MailboxStatusResponse(true, null, false,
                    "The mailbox is switched on but has never been watched. The reason will be "
                            + "in the log from the last start-up.",
                    null, null, null, null, null, null);
        }

        LocalDateTime expiry = state.getWatchExpiry();
        Long hoursLeft = expiry == null ? null
                : Duration.between(LocalDateTime.now(), expiry).toHours();
        boolean healthy = state.getLastWatchError() == null && expiry != null
                && expiry.isAfter(LocalDateTime.now());

        return new MailboxStatusResponse(true, state.getEmailAddress(), healthy,
                summarise(state, expiry, hoursLeft, healthy), expiry, hoursLeft,
                state.getLastWatchedAt(), state.getLastNotifiedAt(), state.getLastHistoryId(),
                state.getLastWatchError());
    }

    /** One sentence someone can read off a screen without knowing any of this. */
    // package-private: these sentences are the warning, so they are worth testing
    static String summarise(GmailWatchState state, LocalDateTime expiry, Long hoursLeft,
                                    boolean healthy) {
        if (healthy) {
            return "Mail is being watched. Gmail keeps notifying us for another " + hoursLeft
                    + " hours, and the watch renews itself well before that runs out.";
        }
        if (expiry != null && expiry.isBefore(LocalDateTime.now())) {
            return "The watch expired at " + expiry + ", so no mail is arriving. "
                    + (state.getLastWatchError() == null
                    ? "Restart the app, or press sync, to start it again."
                    : "Renewing it is failing with: " + state.getLastWatchError());
        }
        return "The watch runs until " + expiry + ", but renewing it is failing, so it will lapse "
                + "unless this is fixed: " + state.getLastWatchError();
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
