package D.A.P.ERP.service.mail;

import D.A.P.ERP.config.MailOrderProperties;
import D.A.P.ERP.entity.MailOrder;
import D.A.P.ERP.entity.MailOrderAttachment;
import D.A.P.ERP.entity.MailOrderFieldConfidence;
import D.A.P.ERP.entity.MailOrderItem;
import D.A.P.ERP.enums.MailOrderStatus;
import D.A.P.ERP.enums.OrderSourceType;
import D.A.P.ERP.payload.ai.ExtractedOrder;
import D.A.P.ERP.payload.ai.ExtractedOrderItem;
import D.A.P.ERP.repo.MailOrderRepository;
import D.A.P.ERP.service.AuditService;
import D.A.P.ERP.service.mail.ai.AiOrderExtractionService;
import D.A.P.ERP.service.mail.ai.ConfidenceFields;
import D.A.P.ERP.service.mail.parse.DocumentParsers;
import D.A.P.ERP.service.mail.parse.DocumentText;
import D.A.P.ERP.service.mail.parse.EmailBodyParser;
import D.A.P.ERP.service.mail.parse.OrderTextNormalizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Takes one mail from Gmail all the way to a row waiting for approval.
 * <p>
 * The whole of one mail is one transaction, and that is what makes the pipeline safe to run
 * again: a mail that fails halfway leaves nothing behind - no half-read order, no row claiming
 * it was handled - so the next notification picks it up from the start. A mail that succeeds is
 * written down with its Gmail id, and the unique column on that id refuses the second attempt.
 * <p>
 * Nothing here creates an SR order. Every mail ends as a row an admin has to look at, however
 * confident the reading was.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MailOrderIngestService {

    private static final String RESOURCE = "Mail order";

    /**
     * How many unsure fields the status sentence names before it stops counting them out. The
     * whole list is on the response; this is only the summary line a person reads first.
     */
    private static final int LOW_CONFIDENCE_NAMED = 4;

    private final MailOrderRepository mailOrderRepository;
    private final GmailClient gmailClient;
    private final DocumentParsers documentParsers;
    private final EmailBodyParser emailBodyParser;
    private final MailAttachmentStorageService attachmentStorage;
    private final AiOrderExtractionService aiOrderExtractionService;
    private final OrderMasterMatcher matcher;
    private final MailOrderProperties properties;
    private final AuditService auditService;

    /** The document an order was read out of, and where it came from. */
    private record OrderDocument(OrderSourceType sourceType, String fileName, String text,
                                 MailOrderAttachment attachment) {
    }

    /**
     * Reads one mail and writes down what it says.
     * <p>
     * Runs in its own transaction, started fresh rather than joined to anything the caller has
     * open: one unreadable mail among twenty must not take the other nineteen down with it.
     *
     * @return the row written, or empty when this mail had already been read
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<MailOrder> ingestMessage(String messageId) {
        if (mailOrderRepository.existsByGmailMessageId(messageId)) {
            log.info("Mail already read, skipping: gmailMessageId={}", messageId);
            return Optional.empty();
        }

        GmailClient.FetchedMessage message = gmailClient.fetch(messageId);
        MailOrder mailOrder = new MailOrder();
        mailOrder.setGmailMessageId(message.id());
        mailOrder.setGmailThreadId(message.threadId());
        mailOrder.setSubject(trim(message.subject(), 1000));
        mailOrder.setFromAddress(trim(message.from(), 320));
        mailOrder.setToAddress(trim(message.to(), 320));
        mailOrder.setReceivedDate(message.receivedDate());

        // The rule that decides whether this is an order at all, applied before anything is
        // read, stored or sent anywhere. A mail that fails it costs one database row.
        if (!SubjectValidator.isOrderSubject(message.subject())) {
            mailOrder.setStatus(MailOrderStatus.NOT_AN_ORDER);
            mailOrder.setStatusReason(SubjectValidator.rejectionReason(message.subject()));
            MailOrder saved = mailOrderRepository.save(mailOrder);
            auditService.recordCreate(RESOURCE, saved.getUid(), describe(saved));
            log.info("Mail is not an order: gmailMessageId={}, subject={}", messageId,
                    message.subject());
            return Optional.of(saved);
        }

        mailOrder.setStatus(MailOrderStatus.PROCESSING);
        // saved now, because the attachments are filed under this row's uid and it does not have
        // one until it has been persisted
        mailOrder = mailOrderRepository.saveAndFlush(mailOrder);

        String bodyText = OrderTextNormalizer.normalise(
                emailBodyParser.parse(message.plainBody(), message.htmlBody()).text());
        mailOrder.setBodyText(bodyText);

        List<String> problems = new ArrayList<>();
        List<OrderDocument> readable = storeAttachments(mailOrder, message, problems);
        Optional<OrderDocument> source = chooseSource(readable, bodyText, problems);

        if (source.isEmpty()) {
            return Optional.of(finish(mailOrder, MailOrderStatus.NEEDS_REVIEW, problems,
                    "Nothing in this mail could be read as an order."));
        }
        OrderDocument document = source.get();
        mailOrder.setSourceType(document.sourceType());
        if (document.attachment() != null) {
            document.attachment().setOrderSource(true);
        }

        AiOrderExtractionService.Extraction extraction;
        try {
            extraction = aiOrderExtractionService.extract(message.subject(), message.from(),
                    document.sourceType(), document.fileName(), document.text());
        } catch (AiOrderExtractionService.ExtractionFailedException e) {
            log.warn("Could not read the order in mail {}: {}", messageId, e.getMessage());
            return Optional.of(finish(mailOrder, MailOrderStatus.FAILED, problems, e.getMessage()));
        }

        apply(mailOrder, extraction);
        problems.addAll(check(mailOrder, extraction.order()));

        MailOrderStatus status = problems.isEmpty() ? MailOrderStatus.READY : MailOrderStatus.NEEDS_REVIEW;
        return Optional.of(finish(mailOrder, status, problems, null));
    }

    // ----------------------------------------------------------------- attachments

    /**
     * Writes down every file the mail carried, keeps the ones an order can arrive in, and reads
     * them.
     * <p>
     * A file we do not read still gets a row. An admin looking at a mail that came out wrong
     * needs to see that there was a second attachment nobody opened - a list showing only what
     * was read would hide exactly the thing they are looking for.
     */
    private List<OrderDocument> storeAttachments(MailOrder mailOrder,
                                                 GmailClient.FetchedMessage message,
                                                 List<String> problems) {
        List<OrderDocument> readable = new ArrayList<>();
        long maxBytes = properties.maxAttachmentSize().toBytes();
        int sequence = 0;

        for (GmailClient.FetchedAttachment attachment : message.attachments()) {
            sequence++;
            MailOrderAttachment row = new MailOrderAttachment();
            row.setFileName(trim(attachment.fileName(), 255));
            row.setContentType(trim(attachment.mimeType(), 150));
            row.setSizeBytes(attachment.sizeBytes());
            mailOrder.addAttachment(row);

            Optional<OrderSourceType> kind = documentParsers.kindOf(attachment.fileName());
            if (kind.isEmpty()) {
                // a logo, a signature image, a calendar invite: recorded, not kept
                row.setSkippedReason(trim(DocumentParsers.unsupportedReason(attachment.fileName()), 500));
                continue;
            }
            if (attachment.sizeBytes() > maxBytes) {
                String reason = "The file " + attachment.fileName() + " is "
                        + attachment.sizeBytes() / (1024 * 1024) + " MB, over the "
                        + maxBytes / (1024 * 1024) + " MB limit, so it was not opened.";
                row.setSkippedReason(trim(reason, 500));
                problems.add(reason);
                continue;
            }

            byte[] bytes = gmailClient.attachmentBytes(message.id(), attachment);
            String path = attachmentStorage.store(mailOrder.getUid(), sequence,
                    attachment.fileName(), bytes, attachment.mimeType());
            // the row is not committed yet; if anything later fails, this file would be an orphan
            deleteFileOnRollback(path);
            row.setStoragePath(path);

            DocumentText parsed = documentParsers.parse(kind.get(), bytes, attachment.fileName());
            if (parsed.hasText()) {
                row.setExtractedText(parsed.text());
                readable.add(new OrderDocument(kind.get(), attachment.fileName(), parsed.text(), row));
            } else {
                row.setSkippedReason(trim(parsed.skippedReason(), 500));
                problems.add(parsed.skippedReason());
            }
        }
        return readable;
    }

    /**
     * Picks the one document the order is read from.
     * <p>
     * An attached document wins over the mail body: when a buyer sends both, the mail is the
     * covering note and the attachment is the order. Among attachments the first readable one is
     * taken, and if there is more than one the mail is flagged rather than guessed at - two
     * order documents in a mail is either one order and a size chart, or two orders, and only a
     * person can tell which.
     */
    private Optional<OrderDocument> chooseSource(List<OrderDocument> readable, String bodyText,
                                                 List<String> problems) {
        if (!readable.isEmpty()) {
            OrderDocument chosen = readable.getFirst();
            if (readable.size() > 1) {
                problems.add("This mail carried " + readable.size() + " readable documents ("
                        + readable.stream().map(OrderDocument::fileName).reduce((a, b) -> a + ", " + b).orElse("")
                        + "). The order was read from " + chosen.fileName() + " - check the others "
                        + "are not a second order.");
            }
            return Optional.of(chosen);
        }
        if (StringUtils.hasText(bodyText)) {
            return Optional.of(new OrderDocument(OrderSourceType.EMAIL_BODY, null, bodyText, null));
        }
        return Optional.empty();
    }

    // ----------------------------------------------------------------- the extraction

    /** Copies what was read onto the row, matching each name to the master it means. */
    private void apply(MailOrder mailOrder, AiOrderExtractionService.Extraction extraction) {
        ExtractedOrder order = extraction.order();

        mailOrder.setExtractedJson(extraction.rawJson());
        mailOrder.setAiModel(extraction.model());
        mailOrder.setAiInputTokens(extraction.inputTokens());
        mailOrder.setAiOutputTokens(extraction.outputTokens());
        mailOrder.setProcessedAt(java.time.LocalDateTime.now());

        mailOrder.setBuyerNameText(trim(order.buyerName(), 300));
        mailOrder.setBuyer(matcher.buyer(order.buyerName()).orElse(null));
        mailOrder.setBuyerOrderNo(trim(order.buyerOrderNo(), 100));
        mailOrder.setOrderDate(matcher.date(order.orderDate()));
        mailOrder.setDeliveryBy(matcher.date(order.deliveryBy()));
        mailOrder.setExFactory(matcher.date(order.exFactory()));

        List<MailOrderItem> items = new ArrayList<>();
        for (ExtractedOrderItem line : order.itemsOrEmpty()) {
            MailOrderItem item = new MailOrderItem();
            item.setItemCodeText(trim(line.itemCode(), 200));
            item.setItemNameText(trim(line.itemName(), 500));
            item.setSizeText(trim(line.size(), 200));
            item.setColourText(trim(line.colour(), 200));
            item.setUnitText(trim(line.unit(), 100));
            item.setQty(line.qty());
            item.setRate(line.rate());
            item.setRemarks(trim(line.remarks(), 500));
            item.setEvidence(trim(line.evidence(), 1000));
            item.setSku(matcher.sku(line).orElse(null));
            // the words become rows here, so a SKU created on approval carries ids like a
            // hand-made one does. No match leaves it null and says so on the screen.
            item.setColour(matcher.colour(item.getColourText()).orElse(null));
            item.setSize(matcher.size(item.getSizeText()).orElse(null));
            items.add(item);
        }
        mailOrder.replaceItems(items);
        mailOrder.replaceLowConfidenceFields(
                lowConfidenceOf(mailOrder, order, properties.ai().confidenceThreshold()));
    }

    /**
     * The fields the reading scored below the threshold, in the order a screen walks them: the
     * order's own first, then line by line.
     * <p>
     * The value written down is the one on the row rather than the one the model sent, because
     * they are not always the same thing - a date the reading could not normalise is null here
     * and a string there, and it is the row a person is looking at. A field scored at or above
     * the threshold produces nothing at all: this list is the answer to "what should I check",
     * not a record of every score. Every score is already in {@code extractedJson}.
     * <p>
     * Static, and given the threshold rather than reading it, so the rule can be tested on a
     * made-up order without a mailbox, a model or a database behind it.
     */
    static List<MailOrderFieldConfidence> lowConfidenceOf(MailOrder mailOrder,
                                                          ExtractedOrder order, int threshold) {
        List<MailOrderFieldConfidence> low = new ArrayList<>();

        Map<String, Object> orderValues = new LinkedHashMap<>();
        orderValues.put("buyerName", mailOrder.getBuyerNameText());
        orderValues.put("buyerOrderNo", mailOrder.getBuyerOrderNo());
        orderValues.put("orderDate", mailOrder.getOrderDate());
        orderValues.put("deliveryBy", mailOrder.getDeliveryBy());
        orderValues.put("exFactory", mailOrder.getExFactory());
        for (String field : ConfidenceFields.ORDER) {
            add(low, null, field, orderValues.get(field), order.confidenceOf(field), threshold);
        }

        // the lines are already numbered by replaceItems, so the two lists walk together
        List<MailOrderItem> rows = mailOrder.getItems();
        List<ExtractedOrderItem> read = order.itemsOrEmpty();
        for (int i = 0; i < rows.size() && i < read.size(); i++) {
            MailOrderItem row = rows.get(i);
            ExtractedOrderItem line = read.get(i);

            Map<String, Object> itemValues = new LinkedHashMap<>();
            itemValues.put("itemCode", row.getItemCodeText());
            itemValues.put("itemName", row.getItemNameText());
            itemValues.put("size", row.getSizeText());
            itemValues.put("colour", row.getColourText());
            itemValues.put("unit", row.getUnitText());
            itemValues.put("qty", row.getQty());
            itemValues.put("rate", row.getRate());
            for (String field : ConfidenceFields.ITEM) {
                add(low, row.getLineOrder(), field, itemValues.get(field),
                        line.confidenceOf(field), threshold);
            }
        }
        return low;
    }

    /**
     * Keeps one score, if it is one worth keeping.
     * <p>
     * An unscored field is left alone rather than given a default. There is no safe default:
     * calling it certain would hide it, calling it doubtful would bury the screen in fields
     * nothing is wrong with.
     */
    private static void add(List<MailOrderFieldConfidence> low, Integer lineOrder, String field,
                            Object value, Integer confidence, int threshold) {
        if (confidence == null || confidence >= threshold) {
            return;
        }
        MailOrderFieldConfidence row = new MailOrderFieldConfidence();
        row.setLineOrder(lineOrder);
        row.setFieldName(field);
        row.setValueText(value == null ? null : trim(String.valueOf(value), 500));
        // a score outside the scale is the model misreading its own instruction, not a field to
        // throw away: clamped, so the screen never shows -3% or 400%
        row.setConfidence(Math.clamp(confidence, 0, 100));
        low.add(row);
    }

    /**
     * Everything about this order that a person ought to look at before it becomes an SR order.
     * <p>
     * None of these stops the row being saved. They are what turns a mail amber instead of
     * green, and they are worded for the admin who will read them off the screen.
     */
    private List<String> check(MailOrder mailOrder, ExtractedOrder order) {
        List<String> problems = new ArrayList<>();

        if (mailOrder.getBuyer() == null) {
            problems.add(StringUtils.hasText(mailOrder.getBuyerNameText())
                    ? "The buyer \"" + mailOrder.getBuyerNameText() + "\" is not in the Buyer "
                            + "Master. Pick the right buyer, or add them first."
                    : "The order does not name a buyer.");
        }
        if (!StringUtils.hasText(mailOrder.getBuyerOrderNo())) {
            problems.add("The order has no order number of the buyer's own.");
        }
        if (mailOrder.getDeliveryBy() == null) {
            problems.add("The order has no delivery date, or the date could not be read "
                    + "unambiguously. An SR order cannot be created without one.");
        }
        if (mailOrder.getItems().isEmpty()) {
            problems.add("No item lines were found in this order.");
        }

        // An ex-factory date is only an ex-factory date if it sits between the two dates either
        // side of it. One that does not is a date read off the wrong line - a print date, an
        // amendment date - and it is worth saying so, because an SR order carrying the wrong
        // one sends goods to the port on the wrong day and nothing downstream questions it.
        if (mailOrder.getExFactory() != null) {
            if (mailOrder.getOrderDate() != null
                    && mailOrder.getExFactory().isBefore(mailOrder.getOrderDate())) {
                problems.add("The ex-factory date (" + mailOrder.getExFactory() + ") is before "
                        + "the order date (" + mailOrder.getOrderDate() + "), so it has probably "
                        + "been read off the wrong line.");
            }
            if (mailOrder.getDeliveryBy() != null
                    && mailOrder.getExFactory().isAfter(mailOrder.getDeliveryBy())) {
                problems.add("The ex-factory date (" + mailOrder.getExFactory() + ") is after the "
                        + "delivery date (" + mailOrder.getDeliveryBy() + "), which cannot be "
                        + "right - goods leave the factory before they arrive.");
            }
        }

        for (MailOrderItem item : mailOrder.getItems()) {
            String label = "Line " + item.getLineOrder() + " ("
                    + describeItem(item) + ")";
            if (item.getQty() == null) {
                problems.add(label + " has no quantity.");
            }
            if (item.getSku() == null) {
                problems.add(label + " does not match any SKU, so approving this will create a "
                        + "new one. Check it is really new before you do.");
                // only worth saying on a line that is about to make a SKU. On a line already
                // matched to one, the SKU's own colour is what counts and the word is only
                // there to check the match by.
                if (StringUtils.hasText(item.getColourText()) && item.getColour() == null) {
                    problems.add(label + ": the colour \"" + item.getColourText() + "\" is not "
                            + "in the Colour Master, so the new SKU will have none. Add it "
                            + "first if it should.");
                }
                if (StringUtils.hasText(item.getSizeText()) && item.getSize() == null) {
                    problems.add(label + ": the size \"" + item.getSizeText() + "\" is not in "
                            + "the Size Master, so the new SKU will have none. Add it first if "
                            + "it should.");
                }
            }
        }

        // Said once, as a count and a list, rather than a line per field. Eight separate
        // sentences about confidence would push the things that actually stop an order being
        // approved off the top of the screen.
        if (!mailOrder.getLowConfidenceFields().isEmpty()) {
            problems.add(mailOrder.getLowConfidenceFields().size()
                    + " field(s) were read with low confidence and should be checked against the "
                    + "document: " + describeLowConfidence(mailOrder) + ".");
        }

        order.conflictsOrEmpty().forEach(conflict ->
                problems.add("The document contradicts itself: " + conflict));

        if (StringUtils.hasText(order.notes())) {
            problems.add("Note from the reading: " + order.notes());
        }

        // A buyer really does send a revision under the number they used before, so this is said
        // and not enforced. Refusing it would block a legitimate order; saying nothing would let
        // the same order be made twice.
        if (StringUtils.hasText(mailOrder.getBuyerOrderNo())) {
            List<MailOrder> already = mailOrderRepository.findByBuyerOrderNoIgnoreCaseAndStatus(
                    mailOrder.getBuyerOrderNo(), MailOrderStatus.APPROVED);
            if (!already.isEmpty()) {
                problems.add("Order number " + mailOrder.getBuyerOrderNo() + " has already been "
                        + "approved from an earlier mail. Check this is a revision and not the "
                        + "same order arriving twice.");
            }
        }
        return problems;
    }

    /**
     * The unsure fields as one readable phrase - {@code deliveryBy (62%), line 2 qty (71%)}.
     * <p>
     * Long orders are cut off after the first few. A sentence naming forty fields is not read by
     * anybody, and the full list is on the response for the screen to show properly.
     */
    private static String describeLowConfidence(MailOrder mailOrder) {
        List<MailOrderFieldConfidence> fields = mailOrder.getLowConfidenceFields();
        String named = fields.stream()
                .limit(LOW_CONFIDENCE_NAMED)
                .map(field -> (field.getLineOrder() == null ? "" : "line " + field.getLineOrder() + " ")
                        + field.getFieldName() + " (" + field.getConfidence() + "%)")
                .collect(java.util.stream.Collectors.joining(", "));
        return fields.size() > LOW_CONFIDENCE_NAMED
                ? named + " and " + (fields.size() - LOW_CONFIDENCE_NAMED) + " more"
                : named;
    }

    // ----------------------------------------------------------------- finishing

    private MailOrder finish(MailOrder mailOrder, MailOrderStatus status, List<String> problems,
                             String headline) {
        List<String> lines = new ArrayList<>();
        if (StringUtils.hasText(headline)) {
            lines.add(headline);
        }
        lines.addAll(problems);

        mailOrder.setStatus(status);
        mailOrder.setStatusReason(trim(String.join(" ", lines), 1000));
        if (mailOrder.getProcessedAt() == null) {
            mailOrder.setProcessedAt(java.time.LocalDateTime.now());
        }

        MailOrder saved = mailOrderRepository.save(mailOrder);
        auditService.recordCreate(RESOURCE, saved.getUid(), describe(saved));
        log.info("Mail read: uid={}, gmailMessageId={}, status={}, source={}, lines={}, problems={}",
                saved.getUid(), saved.getGmailMessageId(), status, saved.getSourceType(),
                saved.getItems().size(), problems.size());

        return saved;
    }

    private static String describeItem(MailOrderItem item) {
        if (StringUtils.hasText(item.getItemCodeText())) {
            return item.getItemCodeText();
        }
        return StringUtils.hasText(item.getItemNameText()) ? item.getItemNameText() : "no description";
    }

    private static String describe(MailOrder mailOrder) {
        return StringUtils.hasText(mailOrder.getBuyerOrderNo())
                ? mailOrder.getBuyerOrderNo()
                : "mail " + mailOrder.getGmailMessageId();
    }

    /** Cuts a value to what its column holds, so a long subject cannot fail the insert. */
    private static String trim(String value, int max) {
        if (value == null) {
            return null;
        }
        String text = value.strip();
        if (text.isEmpty()) {
            return null;
        }
        return text.length() <= max ? text : text.substring(0, max);
    }

    /**
     * Deletes a stored file if this mail's transaction rolls back, so a failed read does not
     * leave files in the bucket with no row pointing at them.
     */
    private void deleteFileOnRollback(String path) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == TransactionSynchronization.STATUS_ROLLED_BACK) {
                    attachmentStorage.delete(path);
                }
            }
        });
    }
}
