package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * What we know about the mailbox we are watching: one row, for one mailbox.
 * <p>
 * Gmail does not send the mail when something arrives. It sends a history id, which means "your
 * mailbox has changed, and here is how far it has got". To find out <em>what</em> changed we ask
 * Gmail for everything between the last history id we dealt with and that one, which is why the
 * last one has to be written down and survive a restart.
 * <p>
 * The watch itself expires after seven days - Google's rule, not ours - so it is checked hourly
 * and renewed once fewer than three days are left. That check is the only scheduled job here, and
 * it does not read mail: it tells Gmail to keep notifying us.
 * <p>
 * {@link #lastWatchError} is why that matters. A renewal failing over and over is the one thing
 * here that nothing else would show, because a mailbox nobody is being notified about looks
 * exactly like a mailbox with no new orders in it.
 */
@Entity
@Table(name = "gmail_watch_state")
@Getter
@Setter
@NoArgsConstructor
public class GmailWatchState extends BaseEntity {

    /** The mailbox being watched. Unique, so one row can only ever describe one mailbox. */
    @Column(nullable = false, unique = true, length = 320)
    private String emailAddress;

    /**
     * How far through the mailbox's history we have read. Everything after this has not been
     * looked at yet.
     * <p>
     * It is only ever moved forward. A notification can arrive out of order - Pub/Sub makes no
     * promise about that - and taking an older id at face value would mean reading the same
     * stretch of history again.
     */
    private Long lastHistoryId;

    /** When Gmail will stop notifying us unless the watch is renewed. */
    private LocalDateTime watchExpiry;

    /** When we last renewed it, for the log and for answering "is this thing on?". */
    private LocalDateTime lastWatchedAt;

    /**
     * Why the last renewal failed, or null when it worked.
     * <p>
     * Written down rather than only logged, because this is the one failure in the whole
     * pipeline that is invisible: a mailbox nobody is being told about looks exactly like a
     * mailbox with no new orders in it. Kept here, it can be put on a screen and asked about.
     */
    @Column(length = 1000)
    private String lastWatchError;

    /** When a notification last arrived, which is the plainest sign the wiring works. */
    private LocalDateTime lastNotifiedAt;
}
