package D.A.P.ERP.controller;

import D.A.P.ERP.enums.MailOrderStatus;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.payload.request.MailOrderItemRequest;
import D.A.P.ERP.payload.request.MailOrderUpdateRequest;
import D.A.P.ERP.payload.response.MailOrderAttachmentResponse;
import D.A.P.ERP.payload.response.MailOrderItemResponse;
import D.A.P.ERP.payload.response.MailOrderResponse;
import D.A.P.ERP.payload.response.MailboxStatusResponse;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.service.MailOrderService;
import D.A.P.ERP.service.mail.GmailNotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * The approval desk: orders that arrived by mail, what was read out of them, and the button that
 * turns one into an SR order.
 * <p>
 * Admins and super admins only, the same two roles that can create an SR order by hand - because
 * approving here is creating one.
 */
@RestController
@RequestMapping("/api/v1/mail-orders")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class MailOrderController {

    private final MailOrderService mailOrderService;
    private final GmailNotificationService gmailNotificationService;

    /**
     * Every mail, or just the ones in one state.
     * <p>
     * {@code ?status=READY} is the approval queue, {@code NEEDS_REVIEW} the pile that wants a
     * closer look, and {@code NOT_AN_ORDER} the mails that were turned away - worth having,
     * because "where did my order go?" is usually answered there.
     */
    @GetMapping
    public ResponseEntity<List<MailOrderResponse>> getAll(
            @RequestParam(name = "status", required = false) String status) {
        return ResponseEntity.ok(StringUtils.hasText(status)
                ? mailOrderService.getByStatus(parseStatus(status))
                : mailOrderService.getAll());
    }

    /**
     * Turned into a status here rather than by Spring, so a misspelt one is a 400 saying which
     * values exist instead of a 500 saying nothing.
     */
    private static MailOrderStatus parseStatus(String status) {
        try {
            return MailOrderStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Unknown status \"" + status + "\". It is one of: "
                    + Arrays.stream(MailOrderStatus.values()).map(Enum::name)
                            .collect(Collectors.joining(", ")));
        }
    }

    // these two sit before /{uid} on purpose: Spring matches a fixed path ahead of a placeholder

    /**
     * Reads the mailbox now instead of waiting to be told about it.
     * <p>
     * Not how mail normally arrives - Gmail pushes a notification the moment one does - but the
     * way to prove the wiring works, and the way to pick things up if a notification was ever
     * missed.
     */
    @PostMapping("/sync")
    public ResponseEntity<MessageResponse> sync() {
        GmailNotificationService.SyncResult result = gmailNotificationService.sync();
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(),
                "Checked the mailbox: " + result.newMessages() + " new mail(s), "
                        + result.read() + " read, " + result.failed() + " failed"));
    }

    /**
     * Whether mail is actually going to arrive.
     * <p>
     * Worth a corner of a screen. Gmail only promises to notify us for seven days at a time, and
     * the watch is renewed long before that - but if renewing keeps failing, the mailbox goes
     * quiet, and a quiet mailbox looks exactly like a mailbox with no new orders in it. This is
     * the only thing that tells the difference. {@code summary} is written to be shown as it is.
     */
    @GetMapping("/mailbox")
    public ResponseEntity<MailboxStatusResponse> mailboxStatus() {
        return ResponseEntity.ok(gmailNotificationService.mailboxStatus());
    }

    @GetMapping("/{uid}")
    public ResponseEntity<MailOrderResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(mailOrderService.getByUid(uid));
    }

    @GetMapping("/{uid}/items")
    public ResponseEntity<List<MailOrderItemResponse>> getItems(@PathVariable String uid) {
        return ResponseEntity.ok(mailOrderService.getItems(uid));
    }

    @GetMapping("/{uid}/attachments")
    public ResponseEntity<List<MailOrderAttachmentResponse>> getAttachments(@PathVariable String uid) {
        return ResponseEntity.ok(mailOrderService.getAttachments(uid));
    }

    /**
     * The order document itself, so whoever approves can read the PDF the order was taken from.
     */
    @GetMapping("/{uid}/attachments/{attachmentUid}/file")
    public ResponseEntity<byte[]> downloadAttachment(@PathVariable String uid,
                                                     @PathVariable String attachmentUid) {
        MailOrderService.AttachmentFile file = mailOrderService.downloadAttachment(uid, attachmentUid);

        MediaType contentType = StringUtils.hasText(file.contentType())
                ? MediaType.parseMediaType(file.contentType())
                : MediaType.APPLICATION_OCTET_STREAM;

        return ResponseEntity.ok()
                .contentType(contentType)
                // inline, so a PDF opens in the browser beside the order instead of downloading
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(file.fileName(), StandardCharsets.UTF_8).toString())
                .body(file.bytes());
    }

    /** Corrects the order's own fields before it is approved. */
    @PatchMapping("/{uid}")
    public ResponseEntity<MailOrderResponse> updateByUid(@PathVariable String uid,
                                                         @Valid @RequestBody MailOrderUpdateRequest request) {
        return ResponseEntity.ok(mailOrderService.updateByUid(uid, request));
    }

    /** Creates the SR order. */
    @PatchMapping("/{uid}/approve")
    public ResponseEntity<MailOrderResponse> approve(@PathVariable String uid) {
        return ResponseEntity.ok(mailOrderService.approve(uid));
    }

    // the lines live under the mail; they have no resource of their own

    @PostMapping("/{uid}/items")
    public ResponseEntity<MailOrderResponse> addItem(@PathVariable String uid,
                                                     @Valid @RequestBody MailOrderItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(mailOrderService.addItem(uid, request));
    }

    @PatchMapping("/{uid}/items/{itemUid}")
    public ResponseEntity<MailOrderResponse> updateItem(@PathVariable String uid,
                                                        @PathVariable String itemUid,
                                                        @Valid @RequestBody MailOrderItemRequest request) {
        return ResponseEntity.ok(mailOrderService.updateItem(uid, itemUid, request));
    }

    @DeleteMapping("/{uid}/items/{itemUid}")
    public ResponseEntity<MessageResponse> deleteItem(@PathVariable String uid,
                                                      @PathVariable String itemUid) {
        mailOrderService.deleteItem(uid, itemUid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(),
                "Mail order line deleted successfully with uid: " + itemUid));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        mailOrderService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(),
                "Mail order deleted successfully with uid: " + uid));
    }
}
