package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.BuyerMaster;
import D.A.P.ERP.entity.CurrencyMaster;
import D.A.P.ERP.entity.Bom;
import D.A.P.ERP.entity.OrderedItem;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.SROrder;
import D.A.P.ERP.entity.SubItemBom;
import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.enums.BomType;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.BomMapper;
import D.A.P.ERP.mapper.SROrderMapper;
import D.A.P.ERP.payload.request.OrderedItemRequest;
import D.A.P.ERP.payload.request.OrderedItemUpdateRequest;
import D.A.P.ERP.payload.request.SROrderCreateRequest;
import D.A.P.ERP.payload.request.SROrderUpdateRequest;
import D.A.P.ERP.payload.response.ApprovedBomResponse;
import D.A.P.ERP.payload.response.OrderedItemResponse;
import D.A.P.ERP.payload.response.SROrderBomResponse;
import D.A.P.ERP.payload.response.SROrderResponse;
import D.A.P.ERP.repo.BomRepository;
import D.A.P.ERP.repo.BuyerMasterRepository;
import D.A.P.ERP.repo.CurrencyMasterRepository;
import D.A.P.ERP.repo.SKUMasterRepository;
import D.A.P.ERP.repo.SROrderRepository;
import D.A.P.ERP.repo.SubItemBomRepository;
import D.A.P.ERP.repo.UserMasterRepository;
import D.A.P.ERP.utils.ChangeTracker;
import D.A.P.ERP.utils.SROrderSnapshot;
import D.A.P.ERP.utils.MaterialLines;
import D.A.P.ERP.utils.SkuImageUrl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SROrderService extends BaseService {

    private static final String RESOURCE = "SR order";

    /**
     * The line fields that send an order back for approval when one of them is edited: what is
     * being made, how much of it, for how much, and to which recipe. The rest of a line - the
     * percentages, the remarks, the production head - leaves the approval where it is, and so do
     * the order's own fields like the buyer and the dates.
     */
    private static final Set<String> APPROVAL_FIELDS = Set.of("sku", "qty", "rate", "bomType");

    private final SROrderRepository srOrderRepository;
    private final BuyerMasterRepository buyerMasterRepository;
    private final CurrencyMasterRepository currencyMasterRepository;
    private final UserMasterRepository userMasterRepository;
    private final SKUMasterRepository skuMasterRepository;
    private final BomRepository bomRepository;
    private final SubItemBomRepository subItemBomRepository;
    private final SROrderMapper srOrderMapper;
    private final BomMapper bomMapper;
    private final AuditService auditService;

    @Transactional
    public SROrderResponse create(SROrderCreateRequest request) {
        SROrder order = srOrderMapper.toEntity(request);
        // the next number in the series; the unique column stops two orders ever sharing one
        order.setIon(srOrderRepository.highestIon() + 1);
        order.setBuyer(findBuyerByUid(request.buyerUid()));
        order.setCurrency(findCurrencyByUidOrNull(request.currencyUid()));
        order.setMerchandiser(findUserByUidOrNull(request.merchandiserUid()));
        order.setMarketingHead(findUserByUidOrNull(request.marketingHeadUid()));
        order.setProductHead(findUserByUidOrNull(request.productHeadUid()));
        buildItems(order, request.items()).forEach(order::addItem);

        SROrder saved = srOrderRepository.save(order);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getBuyerOrderNo());
        log.info("SR order created: uid={}, ion={}{}, buyerOrderNo={}", saved.getUid(), SROrder.ION_PREFIX,
                saved.getIon(), saved.getBuyerOrderNo());

        return srOrderMapper.toResponse(saved);
    }

    public SROrderResponse getByUid(String uid) {
        SROrder order = findByUid(uid);
        log.info("SR order fetched: uid={}", uid);

        return srOrderMapper.toResponse(order);
    }

    public List<SROrderResponse> getAll() {
        List<SROrder> orders = srOrderRepository.findAll();
        log.info("All SR orders fetched: count={}", orders.size());

        return srOrderMapper.toResponseList(orders);
    }

    /**
     * Orders an admin has approved, or the ones still waiting.
     */
    public List<SROrderResponse> getByApproved(boolean approved) {
        if (!approved) {
            // the queue of orders waiting to be looked at, as they stand now
            List<SROrder> pending = srOrderRepository.findByApproved(false);
            log.info("SR orders fetched by approval: approved=false, count={}", pending.size());

            return srOrderMapper.toResponseList(pending);
        }

        // Every order that has ever been approved, shown as it was approved. An order edited
        // since is on both lists at once, and that is the point: this one says what was signed
        // off and is being made, the pending one says what is being asked for instead.
        List<SROrder> everApproved = srOrderRepository.findByEverApproved(true);
        log.info("SR orders fetched by approval: approved=true, count={}", everApproved.size());

        return everApproved.stream().map(srOrderMapper::toApprovedResponse).toList();
    }

    /**
     * Marks an order approved. Approving one that is already approved changes nothing and writes
     * no audit entry, so the button can be pressed twice without leaving a confusing trail.
     */
    @Transactional
    public SROrderResponse approve(String orderUid) {
        SROrder order = findByUid(orderUid);
        if (order.isApproved()) {
            return srOrderMapper.toResponse(order);
        }

        order.setApproved(true);

        List<AuditChange> changes = new ArrayList<>();
        changes.add(new AuditChange("isApprove", false, true));
        // approving is what settles what the order is made to, so every line still without a BOM
        // takes its SKU's most recent one now and keeps it from here on. Fixing it at this moment
        // is what stops a BOM made later moving an order that has already been committed.
        for (OrderedItem item : order.getItems()) {
            if (item.getBomType() == null) {
                BomType chosen = latestBomType(item.getSku());
                if (chosen != null) {
                    item.setBomType(chosen);
                    changes.add(new AuditChange(item.getSku().getItemCode() + ".bomType",
                            null, chosen));
                }
            }
        }
        order.setEverApproved(true);
        // what is approved is what the lines say right now; the copy is what material
        // requirements will read until the next approval, so an edit afterwards cannot move what
        // is being bought on its own
        order.replaceApprovedItems(SROrderSnapshot.of(order));

        auditService.recordUpdate(RESOURCE, order.getUid(), order.getBuyerOrderNo(), changes);

        SROrder saved = srOrderRepository.saveAndFlush(order);
        log.info("SR order approved: uid={}, ion={}{}, approvedLines={}", saved.getUid(),
                SROrder.ION_PREFIX, saved.getIon(), saved.getApprovedItems().size());

        return srOrderMapper.toResponse(saved);
    }

    @Transactional
    public SROrderResponse updateByUid(String uid, SROrderUpdateRequest request) {
        SROrder order = findByUid(uid);
        List<AuditChange> changes = ChangeTracker.changes(request, order);

        // the four links are chosen by uid, so they are compared and swapped by hand
        if (request.buyerUid() != null && !request.buyerUid().equals(order.getBuyer().getUid())) {
            BuyerMaster newBuyer = findBuyerByUid(request.buyerUid());
            changes.add(new AuditChange("buyer", order.getBuyer().getBuyerName(), newBuyer.getBuyerName()));
            order.setBuyer(newBuyer);
        }
        if (request.currencyUid() != null
                && !request.currencyUid().equals(order.getCurrency() != null ? order.getCurrency().getUid() : null)) {
            CurrencyMaster newCurrency = findCurrencyByUid(request.currencyUid());
            String oldCode = order.getCurrency() != null ? order.getCurrency().getCurrencyCode() : null;
            changes.add(new AuditChange("currency", oldCode, newCurrency.getCurrencyCode()));
            order.setCurrency(newCurrency);
        }
        applyUserChange("merchandiser", request.merchandiserUid(), order.getMerchandiser(),
                order::setMerchandiser, changes);
        applyUserChange("marketingHead", request.marketingHeadUid(), order.getMarketingHead(),
                order::setMarketingHead, changes);
        applyUserChange("productHead", request.productHeadUid(), order.getProductHead(),
                order::setProductHead, changes);

        srOrderMapper.updateEntity(request, order);
        auditService.recordUpdate(RESOURCE, uid, order.getBuyerOrderNo(), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        SROrder updated = srOrderRepository.saveAndFlush(order);
        log.info("SR order updated: uid={}, buyerOrderNo={}, changedFields={}", uid, updated.getBuyerOrderNo(),
                ChangeTracker.fieldNames(changes));

        return srOrderMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        SROrder order = findByUid(uid);

        auditService.recordDelete(RESOURCE, uid, order.getBuyerOrderNo());
        srOrderRepository.delete(order);
        log.info("SR order deleted: uid={}, buyerOrderNo={}", uid, order.getBuyerOrderNo());
    }

    /**
     * The type a line is on, for a new line or one being added.
     * <p>
     * Nothing is attached while the order is still waiting for approval: naming a BOM is refused
     * and none is chosen. A pending order is not being made yet, so what it is to be made to is
     * not settled, and picking one anyway would let its requirements be read off a BOM nobody has
     * committed the order to.
     * <p>
     * On an approved order the letter that was asked for is used, or - when nobody asked - the
     * SKU's most recently made BOM. A SKU with no BOM at all leaves the line empty, which is the
     * signal that one has to be made before the line can be worked.
     */
    private BomType bomTypeFor(SROrder order, SKUMaster sku, String bomType) {
        if (bomType != null) {
            requireApprovedForBom(order);
            return parseBomType(sku, bomType);
        }
        return order.isApproved() ? latestBomType(sku) : null;
    }

    /**
     * Sends the order back for approval. Anything that changes what it needs buying has to be
     * looked at again, and until it is the order drops off the material requirements list.
     * <p>
     * Only what moves the figures does this: the BOM a line is made to, how many are ordered,
     * which SKU, and lines appearing or disappearing. A rate, a remark, a percentage or a
     * production head does not change what has to be bought, so it leaves the approval alone.
     */
    private static void needsApproval(SROrder order, List<AuditChange> changes) {
        if (order.isApproved()) {
            changes.add(new AuditChange("isApprove", true, false));
            order.setApproved(false);
        }
    }

    /**
     * Refuses to put a BOM on an order an admin has not approved yet.
     */
    private static void requireApprovedForBom(SROrder order) {
        if (!order.isApproved()) {
            throw new BadRequestException("bomType cannot be set until SR order "
                    + SROrder.ION_PREFIX + order.getIon() + " is approved");
        }
    }

    /** The SKU's most recently made BOM, or none when it has no BOM at all. */
    private BomType latestBomType(SKUMaster sku) {
        return bomRepository.findFirstBySkuOrderByIdDesc(sku).map(Bom::getType).orElse(null);
    }

    /**
     * Turns the letter on a line into a BOM type, and refuses one the SKU has no BOM for. The
     * letter is there to say which BOM the line is made to, so pointing it at a BOM that does
     * not exist is a mistake worth catching now rather than on the shop floor.
     */
    private BomType parseBomType(SKUMaster sku, String bomType) {
        BomType type;
        try {
            type = BomType.valueOf(bomType.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("bomType must be one of A, B, C or D");
        }
        if (!bomRepository.existsBySkuAndType(sku, type)) {
            throw new BadRequestException("SKU " + sku.getItemCode() + " has no BOM of type " + type);
        }
        return type;
    }

    private void applyUserChange(String fieldName, String newUid, UserMaster current,
                                 Consumer<UserMaster> setter, List<AuditChange> changes) {
        String currentUid = current != null ? current.getUid() : null;
        if (newUid == null || newUid.equals(currentUid)) {
            return;
        }
        UserMaster newUser = findUserByUid(newUid);
        changes.add(new AuditChange(fieldName, current != null ? current.getUsername() : null, newUser.getUsername()));
        setter.accept(newUser);
    }

    /**
     * Every line of one order, oldest first.
     */
    public List<OrderedItemResponse> getItems(String orderUid) {
        SROrder order = findByUid(orderUid);
        log.info("SR order lines fetched: orderUid={}, count={}", orderUid, order.getItems().size());

        return srOrderMapper.toItemResponseList(order.getItems());
    }

    /**
     * Adds one line to an order. Nothing already on the order is touched - no line is deleted
     * and rewritten to make room for it.
     */
    @Transactional
    public SROrderResponse addItem(String orderUid, OrderedItemRequest request) {
        SROrder order = findByUid(orderUid);

        OrderedItem item = new OrderedItem();
        item.setSku(findSkuByUid(request.skuUid()));
        item.setQty(request.qty());
        item.setRate(request.rate());
        item.setProdHead(findUserByUidOrNull(request.prodHeadUid()));
        item.setOrderPercent(request.orderPercent());
        item.setProdPercent(request.prodPercent());
        item.setRemarks(request.remarks());
        item.setBomType(bomTypeFor(order, item.getSku(), request.bomType()));
        order.addItem(item);

        List<AuditChange> changes = new ArrayList<>(
                List.of(new AuditChange("itemAdded", null, describe(item))));
        // the BOM was worked out above, while the order was still approved, so this comes after
        needsApproval(order, changes);
        auditService.recordUpdate(RESOURCE, orderUid, order.getBuyerOrderNo(), changes);

        SROrder saved = srOrderRepository.saveAndFlush(order);
        log.info("SR order line added: orderUid={}, sku={}", orderUid, item.getSku().getItemCode());

        return srOrderMapper.toResponse(saved);
    }

    /**
     * Updates one line. Only the fields sent change, and only on that line.
     */
    @Transactional
    public SROrderResponse updateItem(String orderUid, String itemUid, OrderedItemUpdateRequest request) {
        SROrder order = findByUid(orderUid);
        OrderedItem item = findItem(order, itemUid);

        List<AuditChange> changes = ChangeTracker.changes(request, item);
        // bomType is a letter in the request and an enum on the line, so ChangeTracker can only
        // ever see them as different. It is parsed and compared properly further down.
        changes.removeIf(change -> "bomType".equals(change.getFieldName()));

        if (request.skuUid() != null && !request.skuUid().equals(item.getSku().getUid())) {
            SKUMaster newSku = findSkuByUid(request.skuUid());
            changes.add(new AuditChange("sku", item.getSku().getItemCode(), newSku.getItemCode()));
            item.setSku(newSku);
        }
        String currentProdHeadUid = item.getProdHead() != null ? item.getProdHead().getUid() : null;
        if (request.prodHeadUid() != null && !request.prodHeadUid().equals(currentProdHeadUid)) {
            UserMaster newProdHead = findUserByUid(request.prodHeadUid());
            changes.add(new AuditChange("prodHead",
                    item.getProdHead() != null ? item.getProdHead().getUsername() : null,
                    newProdHead.getUsername()));
            item.setProdHead(newProdHead);
        }
        if (request.qty() != null) {
            item.setQty(request.qty());
        }
        if (request.rate() != null) {
            item.setRate(request.rate());
        }
        if (request.orderPercent() != null) {
            item.setOrderPercent(request.orderPercent());
        }
        if (request.prodPercent() != null) {
            item.setProdPercent(request.prodPercent());
        }
        if (request.remarks() != null) {
            item.setRemarks(request.remarks());
        }
        if (request.bomType() != null) {
            requireApprovedForBom(order);
            BomType newType = parseBomType(item.getSku(), request.bomType());
            if (newType != item.getBomType()) {
                changes.add(new AuditChange("bomType", item.getBomType(), newType));
                item.setBomType(newType);
            }
        }
        if (changes.isEmpty()) {
            return srOrderMapper.toResponse(order);
        }

        // each change names its line, so one order's history stays readable. The approval entry
        // is added after, because it belongs to the order rather than to the line.
        List<AuditChange> entries = new ArrayList<>(changes.stream()
                .map(change -> new AuditChange(item.getSku().getItemCode() + "." + change.getFieldName(),
                        change.getOldValue(), change.getNewValue()))
                .toList());
        if (changes.stream().map(AuditChange::getFieldName).anyMatch(APPROVAL_FIELDS::contains)) {
            needsApproval(order, entries);
        }
        auditService.recordUpdate(RESOURCE, orderUid, order.getBuyerOrderNo(), entries);

        SROrder saved = srOrderRepository.saveAndFlush(order);
        log.info("SR order line updated: orderUid={}, itemUid={}, changedFields={}", orderUid, itemUid,
                ChangeTracker.fieldNames(changes));

        return srOrderMapper.toResponse(saved);
    }

    /**
     * Removes one line from an order and leaves the rest alone.
     */
    @Transactional
    public void deleteItem(String orderUid, String itemUid) {
        SROrder order = findByUid(orderUid);
        OrderedItem item = findItem(order, itemUid);

        List<AuditChange> changes = new ArrayList<>(
                List.of(new AuditChange("itemRemoved", describe(item), null)));
        needsApproval(order, changes);
        auditService.recordUpdate(RESOURCE, orderUid, order.getBuyerOrderNo(), changes);

        order.removeItem(item);
        srOrderRepository.saveAndFlush(order);
        log.info("SR order line removed: orderUid={}, itemUid={}", orderUid, itemUid);
    }

    private OrderedItem findItem(SROrder order, String itemUid) {
        return order.getItems().stream()
                .filter(line -> itemUid.equals(line.getUid()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("SR order line", "uid", itemUid));
    }

    // "SKU-1001 x 500" - enough to recognise the line in the audit trail
    private static String describe(OrderedItem item) {
        String qty = item.getQty() == null ? "" : " x " + item.getQty().stripTrailingZeros().toPlainString();
        return item.getSku().getItemCode() + qty;
    }

    /**
     * Turns the lines from the request into entities. Every uid in them is checked here, so a
     * typo fails the whole order rather than saving half of it.
     */
    /**
     * Every line of an order with the BOM it is made to.
     * <p>
     * A line that named a type comes back with that whole BOM. One that did not comes back with
     * the types its SKU has, so the choice can be offered without another call, and a SKU with
     * no BOM at all comes back with an empty list - which is the signal that one has to be made
     * before the order can be worked.
     */
    public List<SROrderBomResponse> getBoms(String orderUid) {
        SROrder order = findByUid(orderUid);

        // one query for every SKU on the order, rather than one per line
        List<String> skuUids = order.getItems().stream().map(item -> item.getSku().getUid()).distinct().toList();
        Map<String, List<Bom>> bySku = new LinkedHashMap<>();
        if (!skuUids.isEmpty()) {
            for (Bom bom : bomRepository.findBySkuUidIn(skuUids)) {
                bySku.computeIfAbsent(bom.getSku().getUid(), k -> new ArrayList<>()).add(bom);
            }
        }

        // a sub item on a BOM may be made here rather than bought in, and then it has a BOM of
        // its own to open. One lookup, remembered as it goes, serves every line: the same sub item
        // on two SKUs is fetched once.
        Map<String, Optional<SubItemBom>> subItemBomCache = new HashMap<>();
        Function<String, SubItemBom> subItemBoms = subItemUid -> subItemBomCache
                .computeIfAbsent(subItemUid, subItemBomRepository::findBySubItemUid)
                .orElse(null);

        List<SROrderBomResponse> lines = new ArrayList<>(order.getItems().size());
        for (OrderedItem item : order.getItems()) {
            List<Bom> boms = bySku.getOrDefault(item.getSku().getUid(), List.of());
            Bom chosen = item.getBomType() == null ? null : boms.stream()
                    .filter(bom -> bom.getType() == item.getBomType())
                    .findFirst()
                    .orElse(null);
            // every type the SKU has, whether or not one is already picked: the line can always
            // be moved to another, and the screen needs the whole list to offer that
            List<String> options = boms.stream()
                    .map(bom -> bom.getType().name())
                    .sorted(Comparator.naturalOrder())
                    .toList();

            SKUMaster sku = item.getSku();
            // the BOM as it was last approved, the same figures the material requirements use,
            // so the two screens never disagree. Its live lines are at /api/v1/boms/{uid}.
            ApprovedBomResponse bom = chosen == null ? null : new ApprovedBomResponse(
                    chosen.getUid(), chosen.getType().name(), chosen.isStatus(), chosen.getRemarks(),
                    MaterialLines.of(chosen, item.getQty(), subItemBoms));
            lines.add(new SROrderBomResponse(item.getUid(), sku.getItemCode(), sku.getUid(),
                    sku.getStyleName(),
                    sku.getImage() == null ? null : sku.getImage().getImagePath(),
                    sku.getImage() == null ? null : SkuImageUrl.of(sku.getUid()),
                    item.getQty(),
                    item.getBomType() == null ? null : item.getBomType().name(),
                    bom, options));
        }
        log.info("SR order BOMs fetched: orderUid={}, lines={}", orderUid, lines.size());

        return lines;
    }

    private List<OrderedItem> buildItems(SROrder order, List<OrderedItemRequest> requested) {
        if (requested == null || requested.isEmpty()) {
            return List.of();
        }
        List<OrderedItem> items = new ArrayList<>(requested.size());
        for (OrderedItemRequest line : requested) {
            OrderedItem item = new OrderedItem();
            item.setSku(findSkuByUid(line.skuUid()));
            item.setQty(line.qty());
            item.setRate(line.rate());
            item.setProdHead(findUserByUidOrNull(line.prodHeadUid()));
            item.setOrderPercent(line.orderPercent());
            item.setProdPercent(line.prodPercent());
            item.setRemarks(line.remarks());
            item.setBomType(bomTypeFor(order, item.getSku(), line.bomType()));
            items.add(item);
        }
        return items;
    }

    private SKUMaster findSkuByUid(String skuUid) {
        return skuMasterRepository.findByUid(skuUid)
                .orElseThrow(() -> new ResourceNotFoundException("SKU", "uid", skuUid));
    }

    /**
     * Finds an order by whichever way it was named: its uid, or its internal order number with or
     * without the SR- in front. A uid is a 26 character ULID, so the three can never be confused.
     */
    private SROrder findByUid(String reference) {
        Long ion = asIon(reference);
        Optional<SROrder> found = ion != null
                ? srOrderRepository.findByIon(ion)
                : srOrderRepository.findByUid(reference);

        return found.orElseThrow(() -> new ResourceNotFoundException(RESOURCE,
                ion != null ? "ion" : "uid", reference));
    }

    // "SR-1" and "1" both mean internal order number 1; anything else is a uid
    private static Long asIon(String reference) {
        String digits = reference.regionMatches(true, 0, SROrder.ION_PREFIX, 0, SROrder.ION_PREFIX.length())
                ? reference.substring(SROrder.ION_PREFIX.length())
                : reference;
        if (digits.isEmpty() || digits.length() > 18 || !digits.chars().allMatch(Character::isDigit)) {
            return null;
        }
        return Long.valueOf(digits);
    }

    private BuyerMaster findBuyerByUid(String buyerUid) {
        return buyerMasterRepository.findByUid(buyerUid)
                .orElseThrow(() -> new ResourceNotFoundException("Buyer", "uid", buyerUid));
    }

    // the currency is optional on an order, so no uid means no currency
    private CurrencyMaster findCurrencyByUidOrNull(String currencyUid) {
        return currencyUid == null ? null : findCurrencyByUid(currencyUid);
    }

    private CurrencyMaster findCurrencyByUid(String currencyUid) {
        return currencyMasterRepository.findByUid(currencyUid)
                .orElseThrow(() -> new ResourceNotFoundException("Currency", "uid", currencyUid));
    }

    // the three user fields are optional, so no uid means nobody is set
    private UserMaster findUserByUidOrNull(String userUid) {
        return userUid == null ? null : findUserByUid(userUid);
    }

    private UserMaster findUserByUid(String userUid) {
        return userMasterRepository.findByUid(userUid)
                .orElseThrow(() -> new ResourceNotFoundException("User", "uid", userUid));
    }
}
