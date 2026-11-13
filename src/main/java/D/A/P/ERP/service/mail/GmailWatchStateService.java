package D.A.P.ERP.service.mail;

import D.A.P.ERP.entity.GmailWatchState;
import D.A.P.ERP.repo.GmailWatchStateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Reads and writes the one row that remembers how far through the mailbox we have read.
 * <p>
 * Kept apart from the service that uses it so each change is its own small transaction. The
 * reading of a batch of mail is not a transaction at all - each mail commits on its own - and
 * the pointer has to be moved separately from any of them.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GmailWatchStateService {

    private final GmailWatchStateRepository gmailWatchStateRepository;

    public Optional<GmailWatchState> find(String emailAddress) {
        return gmailWatchStateRepository.findByEmailAddress(emailAddress);
    }

    /**
     * Writes down that the watch was renewed, creating the row the first time.
     *
     * @param historyId where the mailbox stands now. Only used when there is no pointer yet, so
     *                  that a mailbox being watched for the first time starts from today rather
     *                  than reading everything already in it.
     */
    @Transactional
    public GmailWatchState recordWatch(String emailAddress, Long historyId, LocalDateTime expiry) {
        GmailWatchState state = gmailWatchStateRepository.findByEmailAddress(emailAddress)
                .orElseGet(() -> {
                    GmailWatchState fresh = new GmailWatchState();
                    fresh.setEmailAddress(emailAddress);
                    fresh.setLastHistoryId(historyId);
                    log.info("Now watching {} from historyId {}", emailAddress, historyId);
                    return fresh;
                });
        state.setWatchExpiry(expiry);
        state.setLastWatchedAt(LocalDateTime.now());
        state.setLastWatchError(null);
        return gmailWatchStateRepository.save(state);
    }

    /**
     * Writes down that a renewal failed, so the next hourly attempt knows to try again and a
     * screen can say the mailbox is in trouble before it goes quiet.
     */
    @Transactional
    public void recordWatchFailure(String emailAddress, String reason) {
        gmailWatchStateRepository.findByEmailAddress(emailAddress).ifPresent(state -> {
            state.setLastWatchError(reason == null ? "Renewal failed" : reason);
            gmailWatchStateRepository.save(state);
        });
    }

    /**
     * The one row, whoever it is for.
     * <p>
     * Read this way rather than by address because answering "is the mailbox alright?" must not
     * need a call to Google - the one thing that question is asked about is Google being
     * unreachable.
     */
    public Optional<GmailWatchState> current() {
        return gmailWatchStateRepository.findAll().stream().findFirst();
    }

    @Transactional
    public void recordNotified(String emailAddress) {
        gmailWatchStateRepository.findByEmailAddress(emailAddress).ifPresent(state -> {
            state.setLastNotifiedAt(LocalDateTime.now());
            gmailWatchStateRepository.save(state);
        });
    }

    /**
     * Moves the pointer on, and only ever forwards.
     * <p>
     * Notifications are not promised in order, so an older history id does arrive after a newer
     * one. Taking it at face value would mean reading the same stretch of mailbox again - which
     * is harmless, because the Gmail id stops anything being read twice, but it is work and it
     * is confusing in the log.
     */
    @Transactional
    public void advanceTo(String emailAddress, Long historyId) {
        if (historyId == null) {
            return;
        }
        gmailWatchStateRepository.findByEmailAddress(emailAddress).ifPresent(state -> {
            if (state.getLastHistoryId() == null || historyId > state.getLastHistoryId()) {
                state.setLastHistoryId(historyId);
                gmailWatchStateRepository.save(state);
            }
        });
    }
}
