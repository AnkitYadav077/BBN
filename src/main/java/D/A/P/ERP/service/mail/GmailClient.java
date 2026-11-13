package D.A.P.ERP.service.mail;

import D.A.P.ERP.config.MailOrderProperties;
import com.google.api.client.googleapis.json.GoogleJsonResponseException;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.model.History;
import com.google.api.services.gmail.model.ListHistoryResponse;
import com.google.api.services.gmail.model.ListMessagesResponse;
import com.google.api.services.gmail.model.Message;
import com.google.api.services.gmail.model.MessagePart;
import com.google.api.services.gmail.model.MessagePartHeader;
import com.google.api.services.gmail.model.WatchRequest;
import com.google.api.services.gmail.model.WatchResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Everything this app says to Gmail, in one place.
 * <p>
 * Three jobs: tell Gmail to notify us ({@link #watch}), ask what changed since we last looked
 * ({@link #messageIdsSince}), and fetch a message ({@link #fetch}). Nothing here decides whether
 * a mail is an order or what it says - it hands back what Gmail holds, and the rest of the
 * pipeline reads it.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GmailClient {

    private static final String INBOX = "INBOX";

    /**
     * How far back to read when Gmail's history has aged out from under us - which happens when
     * the app has been down longer than the week or so of history Gmail keeps.
     * <p>
     * Reading a mail twice costs nothing, because its Gmail id is unique and the second insert
     * is refused. Missing one loses an order. So this errs well towards reading too much.
     */
    private static final int MAX_CATCH_UP_MESSAGES = 500;

    private final ObjectProvider<Gmail> gmail;
    private final MailOrderProperties properties;

    /** One message, flattened into the parts the pipeline cares about. */
    public record FetchedMessage(
            String id,
            String threadId,
            Long historyId,
            String subject,
            String from,
            String to,
            LocalDateTime receivedDate,
            String plainBody,
            String htmlBody,
            List<FetchedAttachment> attachments
    ) {
    }

    /** A file hanging off a message. The bytes are fetched separately, only if wanted. */
    public record FetchedAttachment(
            String attachmentId,
            String fileName,
            String mimeType,
            long sizeBytes,
            byte[] inlineBytes
    ) {
    }

    /** What Gmail said when the watch was renewed. */
    public record WatchResult(Long historyId, LocalDateTime expiry) {
    }

    public boolean isEnabled() {
        return properties.enabled() && gmail.getIfAvailable() != null;
    }

    // ----------------------------------------------------------------- the subscription

    /**
     * Asks Gmail to publish a notification to our Pub/Sub topic whenever the inbox changes, and
     * says how far through the history that leaves us.
     * <p>
     * Called with days to spare rather than at the last moment, and again every hour while it
     * is failing: a watch lasts seven days, and the renewal that matters is the one that still
     * has sixty-odd attempts left after the first one fails. A quiet mailbox is the one failure
     * nobody notices.
     */
    public WatchResult watch() {
        WatchRequest request = new WatchRequest()
                .setTopicName(properties.gmail().topicName())
                .setLabelIds(List.of(INBOX))
                .setLabelFilterBehavior("INCLUDE");
        try {
            WatchResponse response = client().users().watch(userId(), request).execute();
            LocalDateTime expiry = response.getExpiration() == null ? null
                    : toLocalDateTime(response.getExpiration());
            log.info("Gmail watch renewed: historyId={}, expires={}", response.getHistoryId(), expiry);

            return new WatchResult(toLong(response.getHistoryId()), expiry);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not start the Gmail watch. Check that "
                    + "gmail-api-push@system.gserviceaccount.com has Publisher on "
                    + properties.gmail().topicName(), e);
        }
    }

    /** Stops Gmail notifying us. Used when the mailbox is being changed over. */
    public void stopWatch() {
        try {
            client().users().stop(userId()).execute();
            log.info("Gmail watch stopped");
        } catch (IOException e) {
            log.warn("Could not stop the Gmail watch: {}", e.getMessage());
        }
    }

    /** Where the mailbox's history stands right now. */
    public Long currentHistoryId() {
        try {
            return toLong(client().users().getProfile(userId()).execute().getHistoryId());
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the Gmail profile", e);
        }
    }

    public String mailboxAddress() {
        try {
            return client().users().getProfile(userId()).execute().getEmailAddress();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the Gmail profile", e);
        }
    }

    // ----------------------------------------------------------------- what changed

    /**
     * The ids of messages that arrived after the given point in the mailbox's history.
     * <p>
     * A notification carries a history id, not a message, so this is the call that turns "your
     * mailbox changed" into "these mails arrived". It returns a set because one message can
     * appear in several history records - added, then labelled - and reading it once is enough.
     * <p>
     * Gmail keeps about a week of history. Ask for a point older than that and it answers 404,
     * which is not an error so much as "that was too long ago": the caller gets an empty result
     * and the history id is reset, rather than the pipeline stopping.
     */
    public Set<String> messageIdsSince(long startHistoryId) {
        Set<String> ids = new LinkedHashSet<>();
        String pageToken = null;
        try {
            do {
                ListHistoryResponse response = client().users().history()
                        .list(userId())
                        .setStartHistoryId(java.math.BigInteger.valueOf(startHistoryId))
                        .setHistoryTypes(List.of("messageAdded"))
                        .setLabelId(INBOX)
                        .setPageToken(pageToken)
                        .execute();

                for (History history : orEmpty(response.getHistory())) {
                    for (var added : orEmpty(history.getMessagesAdded())) {
                        if (added.getMessage() != null) {
                            ids.add(added.getMessage().getId());
                        }
                    }
                }
                pageToken = response.getNextPageToken();
            } while (pageToken != null);

            log.info("Gmail history read: startHistoryId={}, newMessages={}", startHistoryId, ids.size());
            return ids;
        } catch (GoogleJsonResponseException e) {
            if (e.getStatusCode() == 404) {
                // the stored point has aged out of Gmail's history window
                log.warn("Gmail history from {} is no longer available; catching up from the "
                        + "most recent messages instead", startHistoryId);
                return recentMessageIds();
            }
            throw new UncheckedIOException("Could not read the Gmail history", e);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the Gmail history", e);
        }
    }

    /**
     * The most recent inbox messages, used only when the history we wanted has aged out. Reading
     * a mail twice costs nothing - the unique Gmail id refuses the second one - but missing one
     * loses an order, so this errs towards reading too much.
     */
    public Set<String> recentMessageIds() {
        Set<String> ids = new LinkedHashSet<>();
        String pageToken = null;
        try {
            do {
                ListMessagesResponse response = client().users().messages()
                        .list(userId())
                        .setLabelIds(List.of(INBOX))
                        .setMaxResults(100L)
                        .setPageToken(pageToken)
                        .execute();
                for (Message message : orEmpty(response.getMessages())) {
                    ids.add(message.getId());
                }
                pageToken = response.getNextPageToken();
                // deep enough to cover an outage of a week or so at this mailbox's volume, and
                // bounded so a mailbox with ten years of mail in it does not get walked end to end
            } while (pageToken != null && ids.size() < MAX_CATCH_UP_MESSAGES);

            log.info("Catching up from the most recent mail instead of history: messages={}",
                    ids.size());
            return ids;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not list recent Gmail messages", e);
        }
    }

    // ----------------------------------------------------------------- one message

    /**
     * One message with its headers, both bodies and a list of what is attached to it.
     */
    public FetchedMessage fetch(String messageId) {
        Message message;
        try {
            message = client().users().messages().get(userId(), messageId).setFormat("full").execute();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not fetch Gmail message " + messageId, e);
        }

        Parts parts = new Parts();
        walk(message.getPayload(), parts);

        return new FetchedMessage(
                message.getId(),
                message.getThreadId(),
                toLong(message.getHistoryId()),
                header(message, "Subject"),
                header(message, "From"),
                header(message, "To"),
                message.getInternalDate() == null ? null : toLocalDateTime(message.getInternalDate()),
                parts.plain.isEmpty() ? null : String.join("\n", parts.plain),
                parts.html.isEmpty() ? null : String.join("\n", parts.html),
                parts.attachments);
    }

    /**
     * The bytes of an attachment Gmail kept back rather than sending inline. Small files come
     * with the message; anything over a few kilobytes has to be asked for by id.
     */
    public byte[] attachmentBytes(String messageId, FetchedAttachment attachment) {
        if (attachment.inlineBytes() != null) {
            return attachment.inlineBytes();
        }
        try {
            String data = client().users().messages().attachments()
                    .get(userId(), messageId, attachment.attachmentId())
                    .execute()
                    .getData();
            return decode(data);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not fetch attachment " + attachment.fileName()
                    + " of Gmail message " + messageId, e);
        }
    }

    // ----------------------------------------------------------------- walking the MIME tree

    /** What a walk of one message's parts collected. */
    private static final class Parts {
        private final List<String> plain = new ArrayList<>();
        private final List<String> html = new ArrayList<>();
        private final List<FetchedAttachment> attachments = new ArrayList<>();
    }

    /**
     * Walks a message's parts, which are a tree rather than a list: a mail with both a typed
     * body and a file is multipart/mixed wrapping a multipart/alternative, and the text is two
     * levels down.
     * <p>
     * A part is an attachment when it has a file name - not when its type is interesting. A PDF
     * sent as application/octet-stream is still a PDF, and plenty of mail software sends them
     * that way.
     */
    private void walk(MessagePart part, Parts into) {
        if (part == null) {
            return;
        }
        String mimeType = part.getMimeType() == null ? "" : part.getMimeType().toLowerCase(Locale.ROOT);

        if (StringUtils.hasText(part.getFilename())) {
            var body = part.getBody();
            into.attachments.add(new FetchedAttachment(
                    body == null ? null : body.getAttachmentId(),
                    part.getFilename(),
                    mimeType,
                    body == null || body.getSize() == null ? 0L : body.getSize(),
                    body == null || body.getData() == null ? null : decode(body.getData())));
        } else if (mimeType.startsWith("text/plain")) {
            text(part).ifPresent(into.plain::add);
        } else if (mimeType.startsWith("text/html")) {
            text(part).ifPresent(into.html::add);
        }

        for (MessagePart child : orEmpty(part.getParts())) {
            walk(child, into);
        }
    }

    private static Optional<String> text(MessagePart part) {
        if (part.getBody() == null || part.getBody().getData() == null) {
            return Optional.empty();
        }
        return Optional.of(new String(decode(part.getBody().getData()), StandardCharsets.UTF_8));
    }

    private static String header(Message message, String name) {
        if (message.getPayload() == null) {
            return null;
        }
        for (MessagePartHeader header : orEmpty(message.getPayload().getHeaders())) {
            if (name.equalsIgnoreCase(header.getName())) {
                return header.getValue();
            }
        }
        return null;
    }

    /** Gmail encodes with the URL-safe alphabet, and leaves the padding off. */
    private static byte[] decode(String data) {
        return Base64.getUrlDecoder().decode(data.replace("\r", "").replace("\n", ""));
    }

    // ----------------------------------------------------------------- plumbing

    private Gmail client() {
        Gmail client = gmail.getIfAvailable();
        if (client == null) {
            throw new IllegalStateException("The order mailbox is switched off; "
                    + "set erp.mail-order.enabled=true and the Gmail settings to turn it on");
        }
        return client;
    }

    private String userId() {
        return properties.gmail().userId();
    }

    private static <T> List<T> orEmpty(List<T> list) {
        return list == null ? List.of() : list;
    }

    private static Long toLong(java.math.BigInteger value) {
        return value == null ? null : value.longValue();
    }

    private static LocalDateTime toLocalDateTime(long epochMillis) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault());
    }
}
