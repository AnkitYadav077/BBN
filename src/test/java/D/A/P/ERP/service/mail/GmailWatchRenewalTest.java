package D.A.P.ERP.service.mail;

import D.A.P.ERP.entity.GmailWatchState;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The margin that keeps mail arriving.
 * <p>
 * Gmail only promises to notify us for seven days at a time, and there is no setting that
 * changes that, so the watch has to be renewed on a timer. The whole of the risk lives in how
 * much room that timer leaves, and this is where that decision is written down.
 * <p>
 * The failure being defended against is not the expiry. It is a renewal failing over and over
 * while nobody notices, because <strong>a mailbox that has gone quiet looks exactly like a
 * mailbox with no new orders in it</strong>. Every case below errs towards renewing: doing it
 * when it was not needed costs one API call, and not doing it when it was costs every order that
 * arrives afterwards.
 */
class GmailWatchRenewalTest {

    @Test
    void renewsWhenThereIsNothingToGoOn() {
        // nothing watched yet
        assertThat(GmailNotificationService.needsRenewing(null)).isTrue();
        // a row with no expiry on it says nothing about whether Gmail is still notifying us
        assertThat(GmailNotificationService.needsRenewing(state(null, null))).isTrue();
    }

    @Test
    void leavesAHealthyWatchAlone() {
        // six days left of the seven: renewing now would be an API call for nothing
        assertThat(GmailNotificationService.needsRenewing(
                state(LocalDateTime.now().plusDays(6), null))).isFalse();
    }

    @Test
    void renewsWithThreeDaysStillInHand() {
        // The point of renewing early: from here there are about seventy hourly attempts before
        // mail would actually stop arriving. Renewing at the last minute would leave one.
        assertThat(GmailNotificationService.needsRenewing(
                state(LocalDateTime.now().plusDays(2).plusHours(23), null))).isTrue();
        assertThat(GmailNotificationService.needsRenewing(
                state(LocalDateTime.now().plusHours(1), null))).isTrue();
    }

    @Test
    void keepsTryingAfterAFailure() {
        // Days in hand, but the last attempt failed - so try again within the hour rather than
        // tomorrow. This is the case that turns a revoked token from a silent outage into
        // sixty-odd chances to notice.
        assertThat(GmailNotificationService.needsRenewing(
                state(LocalDateTime.now().plusDays(6), "Permission denied on the topic"))).isTrue();
    }

    @Test
    void renewsOneThatHasAlreadyLapsed() {
        assertThat(GmailNotificationService.needsRenewing(
                state(LocalDateTime.now().minusHours(2), null))).isTrue();
    }

    // ---------------------------------------------------------------- what the screen says

    @Test
    void saysHowLongTheNotificationsAreGoodFor() {
        LocalDateTime expiry = LocalDateTime.now().plusHours(158);

        String summary = GmailNotificationService.summarise(
                state(expiry, null), expiry, 158L, true);

        assertThat(summary).contains("158 hours").contains("renews itself");
    }

    @Test
    void namesTheReasonWhenRenewingIsFailing() {
        // Days in hand, so nothing is broken yet - and this is exactly the moment somebody has
        // to be told, because once it lapses there is nothing on any screen to notice.
        LocalDateTime expiry = LocalDateTime.now().plusDays(5);
        String reason = "Check that gmail-api-push@system.gserviceaccount.com has Publisher on "
                + "projects/erp/topics/gmail-orders";

        String summary = GmailNotificationService.summarise(
                state(expiry, reason), expiry, 120L, false);

        assertThat(summary).contains("will lapse").contains(reason);
    }

    @Test
    void saysPlainlyWhenNoMailIsArriving() {
        LocalDateTime expiry = LocalDateTime.now().minusHours(3);

        String summary = GmailNotificationService.summarise(
                state(expiry, "Token has been revoked"), expiry, -3L, false);

        assertThat(summary).contains("expired").contains("Token has been revoked");
    }

    private static GmailWatchState state(LocalDateTime expiry, String error) {
        GmailWatchState state = new GmailWatchState();
        state.setEmailAddress("orders@example.com");
        state.setWatchExpiry(expiry);
        state.setLastWatchError(error);
        return state;
    }
}
