package D.A.P.ERP.controller;

import D.A.P.ERP.config.MailOrderProperties;
import D.A.P.ERP.service.mail.GmailNotificationService;
import D.A.P.ERP.utils.MailOrderJson;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

/**
 * Where Google knocks when a mail arrives.
 * <p>
 * This sits under {@code /public} because Pub/Sub has no login of ours to use. What stands in
 * for one is a secret in the query string that only Google's subscription knows - without it
 * anyone who found the URL could make the app re-read the mailbox on demand.
 * <p>
 * Two things matter about the answer. It has to be quick: Pub/Sub re-sends anything not
 * acknowledged within seconds, and reading a mail takes far longer than that, so the work is
 * handed to another thread and the answer goes back at once. And it has to be 200 even when the
 * body makes no sense - a notification we cannot read will not get better on the fourth attempt,
 * and saying no only makes Google send it again.
 */
@Slf4j
@RestController
@RequestMapping("/public/gmail")
@RequiredArgsConstructor
public class GmailPushController {

    private final MailOrderProperties properties;
    private final GmailNotificationService gmailNotificationService;

    /**
     * One push from the Pub/Sub subscription.
     * <p>
     * The body wraps the real payload twice: Pub/Sub's envelope holds a base64 {@code data}
     * field, and inside that is Gmail's own
     * {@code {"emailAddress": "...", "historyId": 1234}}. The mail itself is in neither - that
     * is what the history id is for.
     */
    @PostMapping("/push")
    public ResponseEntity<Void> push(@RequestParam(name = "token", required = false) String token,
                                     @RequestBody(required = false) String body) {
        if (!tokenMatches(token)) {
            log.warn("A Gmail push arrived with the wrong token and was refused");
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        try {
            JsonNode envelope = MailOrderJson.mapper().readTree(body == null ? "{}" : body);
            String data = envelope.path("message").path("data").asText(null);
            if (data == null) {
                // Pub/Sub sends one of these when a subscription is first wired up
                log.info("Gmail push with no data; nothing to read");
                return ResponseEntity.ok().build();
            }
            JsonNode notification = MailOrderJson.mapper().readTree(
                    new String(Base64.getDecoder().decode(data), StandardCharsets.UTF_8));

            String emailAddress = notification.path("emailAddress").asText(null);
            Long historyId = notification.hasNonNull("historyId")
                    ? notification.get("historyId").asLong() : null;

            // handed over and forgotten about: the answer below must not wait for a PDF to be
            // read and an order to be extracted
            gmailNotificationService.handleNotification(emailAddress, historyId);
        } catch (Exception e) {
            // acknowledged all the same - a push we cannot read is not one a retry will fix
            log.error("Could not make sense of a Gmail push: {}", e.getMessage(), e);
        }
        return ResponseEntity.ok().build();
    }

    /**
     * Compares in constant time, so the secret cannot be worked out one character at a time by
     * measuring how long the comparison takes.
     */
    private boolean tokenMatches(String token) {
        String expected = properties.gmail().pushToken();
        if (expected == null || expected.isBlank() || token == null) {
            return false;
        }
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                token.getBytes(StandardCharsets.UTF_8));
    }
}
