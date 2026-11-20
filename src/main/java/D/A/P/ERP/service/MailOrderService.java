package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.BuyerMaster;
import D.A.P.ERP.entity.MailOrder;
import D.A.P.ERP.entity.MailOrderAttachment;
import D.A.P.ERP.entity.MailOrderItem;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.SROrder;
import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.enums.MailOrderStatus;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.MailOrderMapper;
import D.A.P.ERP.payload.request.MailOrderItemRequest;
import D.A.P.ERP.payload.request.MailOrderUpdateRequest;
import D.A.P.ERP.payload.request.OrderedItemRequest;
import D.A.P.ERP.payload.request.SKUMasterCreateRequest;
import D.A.P.ERP.payload.request.SROrderCreateRequest;
import D.A.P.ERP.payload.response.MailOrderAttachmentResponse;
import D.A.P.ERP.payload.response.MailOrderItemResponse;
import D.A.P.ERP.payload.response.MailOrderResponse;
import D.A.P.ERP.payload.response.SROrderResponse;
import D.A.P.ERP.repo.BuyerMasterRepository;
import D.A.P.ERP.repo.MailOrderRepository;
import D.A.P.ERP.repo.SKUMasterRepository;
import D.A.P.ERP.repo.SROrderRepository;
import D.A.P.ERP.repo.UserMasterRepository;
import D.A.P.ERP.service.mail.MailAttachmentStorageService;
import D.A.P.ERP.utils.ChangeTracker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The approval side of the mail pipeline: looking at what was read, fixing it, and turning it
 * into an SR order.
 * <p>
 * Nothing becomes an SR order without someone pressing approve. The reading is good, and it is
 * still a reading of a document written by somebody else, so there is a person between it and
 * the order that gets made. What the automation buys is not the decision - it is that the person
 * is checking a filled-in form instead of typing one.
 * <p>
 * Approving does not reimplement anything. It builds the ordinary SR order create payload and
 * hands it to {@link SROrderService}, so an order born from a mail goes through exactly the
 * validation, numbering and audit that one typed in by hand does.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MailOrderService extends BaseService {

    private static final String RESOURCE = "Mail order";

    /** The series used when a buyer's order gives no code of its own. */
    private static final String AUTO_SKU_PREFIX = "AUTO-";
    private static final Pattern AUTO_SKU_CODE = Pattern.compile("^AUTO-(\\d+)$");

    private final MailOrderRepository mailOrderRepository;
    private final BuyerMasterRepository buyerMasterRepository;
    private final UserMasterRepository userMasterRepository;
    private final SKUMasterRepository skuMasterRepository;
    private final SROrderRepository srOrderRepository;
    private final SKUMasterService skuMasterService;
    private final SROrderService srOrderService;
    private final MailAttachmentStorageService attachmentStorage;
    private final D.A.P.ERP.service.mail.OrderMasterMatcher matcher;
    private final MailOrderMapper mailOrderMapper;
    private final AuditService auditService;

    /** A stored order document, ready to be sent back over HTTP. */
    public record AttachmentFile(byte[] bytes, String fileName, String contentType) {
    }

    // ----------------------------------------------------------------- reading

    public MailOrderResponse getByUid(String uid) {
        MailOrder mailOrder = findByUid(uid);
        log.info("Mail order fetched: uid={}, status={}", uid, mailOrder.getStatus());

        return mailOrderMapper.toResponse(mailOrder);
    }

    public List<MailOrderResponse> getAll() {
        List<MailOrder> mailOrders = mailOrderRepository.findAll();
        log.info("All mail orders fetched: count={}", mailOrders.size());

        return mailOrderMapper.toResponseList(mailOrders);
    }

    /** The queue for one state: what is waiting, what needs looking at, what was turned away. */
    public List<MailOrderResponse> getByStatus(MailOrderStatus status) {
        List<MailOrder> mailOrders = mailOrderRepository.findByStatus(status);
        log.info("Mail orders fetched by status: status={}, count={}", status, mailOrders.size());

        return mailOrderMapper.toResponseList(mailOrders);
    }

    public List<MailOrderItemResponse> getItems(String uid) {
        return mailOrderMapper.toItemResponseList(findByUid(uid).getItems());
    }

    public List<MailOrderAttachmentResponse> getAttachments(String uid) {
        return mailOrderMapper.toAttachmentResponseList(findByUid(uid).getAttachments());
    }

    /**
     * The order document itself, for the admin who wants to read the PDF the order was taken
     * from before approving it.
     */
    public AttachmentFile downloadAttachment(String uid, String attachmentUid) {
        MailOrder mailOrder = findByUid(uid);
        MailOrderAttachment attachment = mailOrder.getAttachments().stream()
                .filter(a -> a.getUid().equals(attachmentUid))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Mail order attachment", "uid",
                        attachmentUid));

        if (!StringUtils.hasText(attachment.getStoragePath())) {
            throw new ResourceNotFoundException("Mail order attachment file", "uid", attachmentUid);
        }
        if (!attachmentStorage.exists(attachment.getStoragePath())) {
            // the row says there is a file but the bucket disagrees - a wiped volume, usually
            throw new ResourceNotFoundException("Mail order attachment file", "path",
                    attachment.getStoragePath());
        }
        log.info("Mail order attachment downloaded: uid={}, file={}", uid, attachment.getFileName());

        return new AttachmentFile(attachmentStorage.read(attachment.getStoragePath()),
                attachment.getFileName(), attachment.getContentType());
    }

    // ----------------------------------------------------------------- correcting

    /**
     * Corrects the order's own fields: the buyer the name should have matched, a date that was
     * missing, the order number.
     */
    @Transactional
    public MailOrderResponse updateByUid(String uid, MailOrderUpdateRequest request) {
        MailOrder mailOrder = findByUid(uid);
        refuseIfApproved(mailOrder);

        List<AuditChange> changes = new ArrayList<>();
        if (request.buyerUid() != null) {
            BuyerMaster buyer = findBuyer(request.buyerUid());
            record(changes, "buyer", name(mailOrder.getBuyer()), buyer.getBuyerName());
            mailOrder.setBuyer(buyer);
        }
        if (request.merchandiserUid() != null) {
            UserMaster user = findUser(request.merchandiserUid());
            record(changes, "merchandiser", username(mailOrder.getMerchandiser()), user.getUsername());
            mailOrder.setMerchandiser(user);
        }
        if (request.marketingHeadUid() != null) {
            UserMaster user = findUser(request.marketingHeadUid());
            record(changes, "marketingHead", username(mailOrder.getMarketingHead()), user.getUsername());
            mailOrder.setMarketingHead(user);
        }
        if (request.productHeadUid() != null) {
            UserMaster user = findUser(request.productHeadUid());
            record(changes, "productHead", username(mailOrder.getProductHead()), user.getUsername());
            mailOrder.setProductHead(user);
        }

        // the plain fields, which line up by name with the entity
        changes.addAll(ChangeTracker.changes(request, mailOrder));
        if (request.buyerOrderNo() != null) {
            mailOrder.setBuyerOrderNo(request.buyerOrderNo());
        }
        if (request.orderDate() != null) {
            mailOrder.setOrderDate(request.orderDate());
        }
        if (request.deliveryBy() != null) {
            mailOrder.setDeliveryBy(request.deliveryBy());
        }
        if (request.exFactory() != null) {
            mailOrder.setExFactory(request.exFactory());
        }

        if (changes.isEmpty()) {
            log.info("Mail order unchanged: uid={}", uid);
            return mailOrderMapper.toResponse(mailOrder);
        }

        auditService.recordUpdate(RESOURCE, uid, describe(mailOrder), changes);
        MailOrder saved = mailOrderRepository.save(mailOrder);
        log.info("Mail order updated: uid={}, fields={}", uid, ChangeTracker.fieldNames(changes));

        return mailOrderMapper.toResponse(saved);
    }

    /**
     * Corrects one line - the usual reason being that the wrong SKU was matched, or a quantity
     * was read wrong.
     */
    @Transactional
    public MailOrderResponse updateItem(String uid, String itemUid, MailOrderItemRequest request) {
        MailOrder mailOrder = findByUid(uid);
        refuseIfApproved(mailOrder);
        MailOrderItem item = findItem(mailOrder, itemUid);

        List<AuditChange> changes = new ArrayList<>();
        if (request.skuUid() != null) {
            SKUMaster sku = findSku(request.skuUid());
            record(changes, "line" + item.getLineOrder() + ".sku",
                    item.getSku() == null ? null : item.getSku().getItemCode(), sku.getItemCode());
            item.setSku(sku);
            // an admin pointing the line at a real SKU undoes any earlier promise to make one
            item.setSkuAutoCreated(false);
        }
        applyText(changes, item, request);

        if (changes.isEmpty()) {
            return mailOrderMapper.toResponse(mailOrder);
        }
        auditService.recordUpdate(RESOURCE, uid, describe(mailOrder), changes);
        log.info("Mail order line updated: uid={}, itemUid={}, fields={}", uid, itemUid,
                ChangeTracker.fieldNames(changes));

        return mailOrderMapper.toResponse(mailOrderRepository.save(mailOrder));
    }

    /** Adds a line the reading missed. */
    @Transactional
    public MailOrderResponse addItem(String uid, MailOrderItemRequest request) {
        MailOrder mailOrder = findByUid(uid);
        refuseIfApproved(mailOrder);

        MailOrderItem item = new MailOrderItem();
        item.setSku(request.skuUid() == null ? null : findSku(request.skuUid()));
        applyText(new ArrayList<>(), item, request);
        // added by hand, so it has no quoted source in the document
        item.setEvidence("Added by hand, not read from the document");
        mailOrder.addItem(item);

        auditService.recordUpdate(RESOURCE, uid, describe(mailOrder),
                List.of(new AuditChange("lineAdded", null, describeItem(item))));
        log.info("Mail order line added: uid={}, line={}", uid, item.getLineOrder());

        return mailOrderMapper.toResponse(mailOrderRepository.save(mailOrder));
    }

    /** Drops a line the reading should not have produced - a subtotal row read as an item. */
    @Transactional
    public MailOrderResponse deleteItem(String uid, String itemUid) {
        MailOrder mailOrder = findByUid(uid);
        refuseIfApproved(mailOrder);
        MailOrderItem item = findItem(mailOrder, itemUid);

        auditService.recordUpdate(RESOURCE, uid, describe(mailOrder),
                List.of(new AuditChange("lineRemoved", describeItem(item), null)));
        mailOrder.removeItem(item);
        // the remaining lines close the gap, so line numbers stay 1, 2, 3
        renumber(mailOrder);
        log.info("Mail order line deleted: uid={}, itemUid={}", uid, itemUid);

        return mailOrderMapper.toResponse(mailOrderRepository.save(mailOrder));
    }

    // ----------------------------------------------------------------- approving

    /**
     * Turns the mail into an SR order.
     * <p>
     * Approving twice changes nothing and writes no audit entry, so the button can be pressed
     * again without leaving a confusing trail or a second order.
     * <p>
     * A line matching no SKU creates one here, carrying only what the mail said. That SKU is
     * marked as auto-created, because it has none of the detail - size, colour, GSM, stages -
     * that making the thing needs, and somebody has to fill those in before it can be produced.
     */
    @Transactional
    public MailOrderResponse approve(String uid) {
        MailOrder mailOrder = findByUid(uid);
        if (mailOrder.getStatus() == MailOrderStatus.APPROVED) {
            return mailOrderMapper.toResponse(mailOrder);
        }
        requireReadyToApprove(mailOrder);

        // every line gets a SKU, found or made, before the order payload is built
        for (MailOrderItem item : mailOrder.getItems()) {
            if (item.getSku() == null) {
                item.setSku(createSkuFrom(item, mailOrder.getBuyer()));
                item.setSkuAutoCreated(true);
            }
        }

        List<OrderedItemRequest> lines = mailOrder.getItems().stream()
                .map(item -> new OrderedItemRequest(
                        item.getSku().getUid(),
                        item.getQty(),
                        item.getRate(),
                        uidOf(item.getProdHead()),
                        null,          // order percent
                        null,          // production percent
                        item.getRemarks(),
                        null))         // which BOM: settled when the SR order is approved
                .toList();

        SROrderResponse created = srOrderService.create(new SROrderCreateRequest(
                mailOrder.getBuyer().getUid(),
                mailOrder.getBuyerOrderNo(),
                mailOrder.getOrderDate(),
                mailOrder.getDeliveryBy(),
                mailOrder.getExFactory(),
                uidOf(mailOrder.getMerchandiser()),
                uidOf(mailOrder.getMarketingHead()),
                uidOf(mailOrder.getProductHead()),
                lines));

        SROrder srOrder = srOrderRepository.findByUid(created.uid())
                .orElseThrow(() -> new IllegalStateException(
                        "The SR order just created could not be read back: " + created.uid()));
        // the only place this is ever set: an order typed in by hand cannot reach it, because
        // it is not on the create request at all
        srOrder.setByMail(true);
        mailOrder.setSrOrder(srOrder);
        mailOrder.setStatus(MailOrderStatus.APPROVED);
        mailOrder.setStatusReason("Approved; " + created.ion() + " created from this mail.");

        auditService.recordUpdate(RESOURCE, uid, describe(mailOrder),
                List.of(new AuditChange("status", MailOrderStatus.NEEDS_REVIEW, MailOrderStatus.APPROVED),
                        new AuditChange("srOrder", null, created.ion())));
        MailOrder saved = mailOrderRepository.save(mailOrder);
        log.info("Mail order approved: uid={}, srOrder={}, buyerOrderNo={}, lines={}",
                uid, created.ion(), mailOrder.getBuyerOrderNo(), lines.size());

        return mailOrderMapper.toResponse(saved);
    }

    /**
     * Everything an SR order cannot be created without, checked at the moment of approving
     * rather than trusted from the status.
     * <p>
     * The status was decided when the mail was read, and an admin has been editing it since. It
     * is a signal, not a guarantee, so the things that would otherwise fail deeper in - with a
     * message about a uid - are checked here where they can be explained.
     */
    private void requireReadyToApprove(MailOrder mailOrder) {
        List<String> missing = new ArrayList<>();
        if (mailOrder.getBuyer() == null) {
            missing.add("a buyer" + (StringUtils.hasText(mailOrder.getBuyerNameText())
                    ? " (the mail said \"" + mailOrder.getBuyerNameText() + "\", which matches no "
                            + "Buyer Master record)" : ""));
        }
        if (!StringUtils.hasText(mailOrder.getBuyerOrderNo())) {
            missing.add("the buyer's order number");
        }
        if (mailOrder.getDeliveryBy() == null) {
            missing.add("a delivery date");
        }
        if (mailOrder.getItems().isEmpty()) {
            missing.add("at least one item line");
        }
        if (!missing.isEmpty()) {
            throw new BadRequestException("This mail cannot be approved yet; it still needs "
                    + String.join(", ", missing) + ". Fill it in and approve again.");
        }
    }

    /**
     * Makes a SKU out of what the mail said about an item.
     * <p>
     * The code is the buyer's own where they gave one, because that is what makes the same item
     * match next time the same buyer orders it. Where they gave none, or where the one they gave
     * is already taken by a different SKU, a code is handed out from the AUTO- series instead.
     */
    private SKUMaster createSkuFrom(MailOrderItem item, BuyerMaster buyer) {
        String itemCode = usableItemCode(item.getItemCodeText());
        String styleName = firstNonBlank(item.getItemNameText(), item.getItemCodeText(), itemCode);

        String created = skuMasterService.create(new SKUMasterCreateRequest(
                styleName,
                itemCode,
                null,                                  // item type
                item.getItemNameText(),                // the name the buyer knows it by
                null,                                  // barcode
                buyer.getUid(),
                true,
                // the rows the words were matched to, so a SKU born from a mail is the same
                // shape as one somebody typed in: ids, not words. Null where the master does
                // not hold what the order named - which the screen has already said out loud.
                item.getSize() == null ? null : item.getSize().getUid(),
                item.getColour() == null ? null : item.getColour().getUid(),
                null, null,                            // loom type, shape
                null,                                  // composition
                null, null, null, null,                // gsm, fg gsm, weight, blank area
                null,                                  // unit
                null,                                  // hsn code
                describeForSku(item))).uid();

        log.info("SKU created from a mail order line: itemCode={}, styleName={}, buyer={}",
                itemCode, styleName, buyer.getBuyerName());

        return skuMasterRepository.findByUid(created)
                .orElseThrow(() -> new IllegalStateException(
                        "The SKU just created could not be read back: " + created));
    }

    /**
     * The buyer's code if it is free, otherwise the next number in the AUTO- series.
     * <p>
     * The next number is worked out from the codes already handed out and then walked forward
     * until one is actually free, so deleting a SKU in the middle of the series cannot cause the
     * next one to collide with a code that is still in use.
     */
    private String usableItemCode(String fromMail) {
        if (StringUtils.hasText(fromMail)
                && !skuMasterRepository.existsByItemCodeIgnoreCase(fromMail.trim())) {
            return fromMail.trim();
        }

        long next = 1;
        for (String code : skuMasterRepository.autoGeneratedItemCodes()) {
            Matcher matcher = AUTO_SKU_CODE.matcher(code.toUpperCase(Locale.ROOT));
            if (matcher.matches()) {
                next = Math.max(next, Long.parseLong(matcher.group(1)) + 1);
            }
        }
        String candidate = AUTO_SKU_PREFIX + "%06d".formatted(next);
        while (skuMasterRepository.existsByItemCodeIgnoreCase(candidate)) {
            candidate = AUTO_SKU_PREFIX + "%06d".formatted(++next);
        }
        return candidate;
    }

    /**
     * What the mail said about the item that the SKU has no field for. It goes in the
     * description so the detail is not lost between the mail and whoever completes the SKU.
     */
    private static String describeForSku(MailOrderItem item) {
        List<String> parts = new ArrayList<>();
        parts.add("Created from an order mail.");
        if (StringUtils.hasText(item.getSizeText())) {
            parts.add("Size as ordered: " + item.getSizeText() + ".");
        }
        if (StringUtils.hasText(item.getColourText())) {
            parts.add("Colour as ordered: " + item.getColourText() + ".");
        }
        if (StringUtils.hasText(item.getUnitText())) {
            parts.add("Unit as ordered: " + item.getUnitText() + ".");
        }
        parts.add("Size, colour, unit and the production stages still have to be filled in.");

        String description = String.join(" ", parts);
        return description.length() > 1000 ? description.substring(0, 1000) : description;
    }

    // ----------------------------------------------------------------- deleting

    /**
     * Throws away a mail nobody is going to act on - spam that slipped through, or a duplicate.
     * The files it brought go with it.
     */
    @Transactional
    public void deleteByUid(String uid) {
        MailOrder mailOrder = findByUid(uid);
        if (mailOrder.getSrOrder() != null) {
            throw new BadRequestException("This mail cannot be deleted: it created "
                    + SROrder.ION_PREFIX + mailOrder.getSrOrder().getIon()
                    + ", and that order's record of where it came from would go with it.");
        }

        List<String> paths = mailOrder.getAttachments().stream()
                .map(MailOrderAttachment::getStoragePath)
                .filter(StringUtils::hasText)
                .toList();

        auditService.recordDelete(RESOURCE, uid, describe(mailOrder));
        mailOrderRepository.delete(mailOrder);
        mailOrderRepository.flush();
        // only now the row is certainly gone: a file deleted before a failed delete would leave
        // a row pointing at nothing
        paths.forEach(attachmentStorage::delete);
        log.info("Mail order deleted: uid={}, files={}", uid, paths.size());
    }

    // ----------------------------------------------------------------- plumbing

    private void applyText(List<AuditChange> changes, MailOrderItem item,
                           MailOrderItemRequest request) {
        String line = "line" + (item.getLineOrder() == null ? "" : item.getLineOrder()) + ".";
        if (request.itemCode() != null) {
            record(changes, line + "itemCode", item.getItemCodeText(), request.itemCode());
            item.setItemCodeText(request.itemCode());
        }
        if (request.itemName() != null) {
            record(changes, line + "itemName", item.getItemNameText(), request.itemName());
            item.setItemNameText(request.itemName());
        }
        if (request.size() != null) {
            record(changes, line + "size", item.getSizeText(), request.size());
            item.setSizeText(request.size());
            // corrected words are matched again, or the row would still point at what the
            // reading got wrong
            item.setSize(matcher.size(request.size()).orElse(null));
        }
        if (request.colour() != null) {
            record(changes, line + "colour", item.getColourText(), request.colour());
            item.setColourText(request.colour());
            item.setColour(matcher.colour(request.colour()).orElse(null));
        }
        if (request.unit() != null) {
            record(changes, line + "unit", item.getUnitText(), request.unit());
            item.setUnitText(request.unit());
        }
        if (request.qty() != null) {
            record(changes, line + "qty", item.getQty(), request.qty());
            item.setQty(request.qty());
        }
        if (request.rate() != null) {
            record(changes, line + "rate", item.getRate(), request.rate());
            item.setRate(request.rate());
        }
        if (request.prodHeadUid() != null) {
            UserMaster prodHead = findUser(request.prodHeadUid());
            record(changes, line + "prodHead",
                    item.getProdHead() == null ? null : item.getProdHead().getUsername(),
                    prodHead.getUsername());
            item.setProdHead(prodHead);
        }
        if (request.remarks() != null) {
            record(changes, line + "remarks", item.getRemarks(), request.remarks());
            item.setRemarks(request.remarks());
        }
    }

    private static void record(List<AuditChange> changes, String field, Object oldValue,
                               Object newValue) {
        if (!java.util.Objects.equals(oldValue, newValue)) {
            changes.add(new AuditChange(field, oldValue, newValue));
        }
    }

    private static void renumber(MailOrder mailOrder) {
        int line = 1;
        for (MailOrderItem item : mailOrder.getItems()) {
            item.setLineOrder(line++);
        }
    }

    private static void refuseIfApproved(MailOrder mailOrder) {
        if (mailOrder.getStatus() == MailOrderStatus.APPROVED) {
            throw new BadRequestException("This mail has already been approved as "
                    + SROrder.ION_PREFIX + mailOrder.getSrOrder().getIon()
                    + "; change that order instead.");
        }
    }

    private MailOrder findByUid(String uid) {
        return mailOrderRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private static MailOrderItem findItem(MailOrder mailOrder, String itemUid) {
        return mailOrder.getItems().stream()
                .filter(item -> item.getUid().equals(itemUid))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Mail order line", "uid", itemUid));
    }

    private BuyerMaster findBuyer(String uid) {
        return buyerMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Buyer", "uid", uid));
    }

    private UserMaster findUser(String uid) {
        return userMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("User", "uid", uid));
    }

    private SKUMaster findSku(String uid) {
        return skuMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("SKU", "uid", uid));
    }

    private static String uidOf(UserMaster user) {
        return user == null ? null : user.getUid();
    }

    private static String name(BuyerMaster buyer) {
        return buyer == null ? null : buyer.getBuyerName();
    }

    private static String username(UserMaster user) {
        return user == null ? null : user.getUsername();
    }

    private static String describe(MailOrder mailOrder) {
        return StringUtils.hasText(mailOrder.getBuyerOrderNo())
                ? mailOrder.getBuyerOrderNo()
                : "mail " + mailOrder.getGmailMessageId();
    }

    private static String describeItem(MailOrderItem item) {
        return firstNonBlank(item.getItemCodeText(), item.getItemNameText(), "no description");
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }
}
