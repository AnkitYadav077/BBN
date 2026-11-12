package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.PStageMaster;
import D.A.P.ERP.entity.PlantUnitMaster;
import D.A.P.ERP.entity.PurchaseOrder;
import D.A.P.ERP.entity.PurchaseOrderItem;
import D.A.P.ERP.entity.PurchaseOrderItemMaterial;
import D.A.P.ERP.entity.SROrder;
import D.A.P.ERP.entity.SubItemBom;
import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.entity.VendorMaster;
import D.A.P.ERP.entity.core.ApprovedBomLine;
import D.A.P.ERP.enums.MaterialType;
import D.A.P.ERP.enums.SubItemType;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.payload.request.PurchaseOrderCreateRequest;
import D.A.P.ERP.payload.request.PurchaseOrderItemRequest;
import D.A.P.ERP.payload.request.PurchaseOrderUpdateRequest;
import D.A.P.ERP.payload.response.MaterialTotalResponse;
import D.A.P.ERP.payload.response.PoRequirementBomLineResponse;
import D.A.P.ERP.payload.response.PoRequirementLineResponse;
import D.A.P.ERP.payload.response.PoRequirementResponse;
import D.A.P.ERP.payload.response.PurchaseOrderItemMaterialResponse;
import D.A.P.ERP.payload.response.PurchaseOrderItemResponse;
import D.A.P.ERP.payload.response.PurchaseOrderResponse;
import D.A.P.ERP.repo.AccessoriesMasterRepository;
import D.A.P.ERP.repo.PStageMasterRepository;
import D.A.P.ERP.repo.PlantUnitMasterRepository;
import D.A.P.ERP.repo.PurchaseOrderRepository;
import D.A.P.ERP.repo.SROrderRepository;
import D.A.P.ERP.repo.SubItemBomRepository;
import D.A.P.ERP.repo.SubItemMasterRepository;
import D.A.P.ERP.repo.UserMasterRepository;
import D.A.P.ERP.repo.VendorMasterRepository;
import D.A.P.ERP.repo.YarnMasterRepository;
import D.A.P.ERP.utils.ChangeTracker;
import D.A.P.ERP.utils.MaterialLines;
import D.A.P.ERP.utils.SubItemBomSnapshot;
import D.A.P.ERP.utils.RequirementKey;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Buying what an SR order needs.
 * <p>
 * A purchase order is cut against an SR order, from what its approved bills of material work out
 * to. Ask {@link #getRequirements} for one kind of material and it gives a row per material,
 * colour and unit - added up across every SKU on the order - with how much is required, how much
 * has already been ordered, and what is left. Cut an order for some or all of that balance.
 * <p>
 * Three things follow from how it is used, and all three are enforced here:
 * <ul>
 *   <li><strong>Split by vendor.</strong> One order goes to one vendor, so 180 Kg can be bought
 *       from three vendors by cutting three orders. Each one's quantity comes off the balance.</li>
 *   <li><strong>Split over time.</strong> An order need not cover every material, nor all of any
 *       one. Order 80 Kg of the 180 today and the rest shows as 100 Kg left tomorrow.</li>
 *   <li><strong>Never more than is needed.</strong> A line is refused if it would take the
 *       ordered quantity past the requirement, counting what other orders have already taken.</li>
 * </ul>
 * <p>
 * Nothing about required, ordered or balance is stored. Required comes from the approved BOMs
 * through {@link MaterialRequirementService}, ordered by adding up every purchase order line
 * already cut against the SR order. Keeping them in a column would mean two answers to one
 * question, and the stored one going stale the moment a BOM is approved.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PurchaseOrderService extends BaseService {

    private static final String RESOURCE = "Purchase order";
    private static final int QTY_SCALE = 4;
    private static final int MONEY_SCALE = 2;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final String PO_NO_PREFIX = "PO/";

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SROrderRepository srOrderRepository;
    private final VendorMasterRepository vendorMasterRepository;
    private final UserMasterRepository userMasterRepository;
    private final PlantUnitMasterRepository plantUnitMasterRepository;
    private final PStageMasterRepository pstageMasterRepository;
    private final YarnMasterRepository yarnMasterRepository;
    private final SubItemMasterRepository subItemMasterRepository;
    private final AccessoriesMasterRepository accessoriesMasterRepository;
    private final SubItemBomRepository subItemBomRepository;
    private final MaterialRequirementService materialRequirementService;
    private final AuditService auditService;

    // ------------------------------------------------------------------ what is left to buy

    /**
     * What one SR order still needs of one kind of material.
     * <p>
     * The requirement itself comes from {@link MaterialRequirementService}, so this screen and
     * the material requirements screen can never disagree: both read the approved copy of the
     * order and the approved copies of its BOMs, and both open a sub item that is made here into
     * what it is made of.
     */
    /** Without the sub items' own BOMs, which is all the yarn and accessory screens want. */
    public PoRequirementResponse getRequirements(String srOrderUid, String materialType) {
        return getRequirements(srOrderUid, materialType, false);
    }

    public PoRequirementResponse getRequirements(String srOrderUid, String materialType,
                                                 boolean withBom) {
        MaterialType type = parseMaterialType(materialType);
        SROrder order = srOrderRepository.findByUid(srOrderUid)
                .orElseThrow(() -> new ResourceNotFoundException("SR order", "uid", srOrderUid));

        List<PoRequirementLineResponse> lines = requirementLines(srOrderUid, type, withBom)
                .values().stream().toList();
        log.info("Purchase requirements fetched: srOrderUid={}, materialType={}, lines={}",
                srOrderUid, type, lines.size());

        return new PoRequirementResponse(
                order.getUid(), SROrder.ION_PREFIX + order.getIon(), order.getBuyerOrderNo(),
                order.getOrderDate(), order.getExFactory(), order.getDeliveryBy(),
                order.getBuyer().getBuyerCode(), order.getBuyer().getBuyerName(),
                type.name(), lines);
    }

    /**
     * The requirement rows of one material type, keyed the same way a purchase order line is, so
     * the two can be matched.
     */
    private Map<String, PoRequirementLineResponse> requirementLines(String srOrderUid,
                                                                    MaterialType type) {
        return requirementLines(srOrderUid, type, false);
    }

    private Map<String, PoRequirementLineResponse> requirementLines(String srOrderUid,
                                                                    MaterialType type,
                                                                    boolean withBom) {
        List<MaterialTotalResponse> totals = materialRequirementService
                .getByOrderUid(srOrderUid).totals();
        Map<String, BigDecimal> orderedByKey = orderedByKey(srOrderUid);

        Map<String, PoRequirementLineResponse> lines = new LinkedHashMap<>();
        for (MaterialTotalResponse total : totals) {
            if (!type.name().equals(total.materialType())) {
                continue;
            }
            String key = key(total.materialType(), total.materialUid(), total.colour(), total.unit());
            BigDecimal ordered = orderedByKey.getOrDefault(key, BigDecimal.ZERO);
            // an order cut before a BOM was cut back can leave more ordered than required; the
            // balance is nothing left rather than a negative amount to buy
            BigDecimal balance = total.totalReqdQty().subtract(ordered).max(BigDecimal.ZERO);

            // only a sub item has a BOM of its own to open
            SubItemBom ownBom = total.materialType().equals(MaterialType.SUB_ITEM.name())
                    ? subItemBomRepository.findBySubItemUid(total.materialUid()).orElse(null)
                    : null;
            boolean bomApproved = ownBom != null && !approvedLinesOf(ownBom).isEmpty();

            lines.put(key, new PoRequirementLineResponse(
                    total.material(), total.materialUid(), total.materialType(), total.usedIn(),
                    total.colour(), total.size(), total.unit(),
                    qty(total.totalReqdQty()), qty(ordered), qty(balance),
                    bomApproved,
                    withBom && bomApproved ? bomLines(ownBom) : List.of()));
        }
        return lines;
    }

    /**
     * What a sub item is made of, per one of it, from its BOM as it was last approved.
     * <p>
     * The quantities already carry the waste on each line, so multiplying by how many are being
     * made gives what has to go out with a job work order and nothing further has to be added.
     */
    private static List<PoRequirementBomLineResponse> bomLines(SubItemBom bom) {
        List<PoRequirementBomLineResponse> lines = new ArrayList<>();
        for (ApprovedBomLine line : approvedLinesOf(bom)) {
            lines.add(new PoRequirementBomLineResponse(
                    line.getMaterialName(), line.getMaterialUid(), line.getMaterialType(),
                    line.getColour(), line.getUnitName(), line.getStage(),
                    MaterialLines.required(line.getUnitQty(), line.getWaste(), BigDecimal.ONE)));
        }
        return lines;
    }

    /**
     * A sub item BOM's lines as they were last approved. One approved before the saved copy
     * existed has none of its own, so its live lines are read instead; one never approved gives
     * nothing, which is what "no approved BOM" on the screen means.
     */
    private static List<? extends ApprovedBomLine> approvedLinesOf(SubItemBom bom) {
        List<? extends ApprovedBomLine> approved = bom.getApprovedLines();
        if (approved.isEmpty() && bom.isStatus()) {
            return SubItemBomSnapshot.of(bom);
        }
        return approved;
    }

    /**
     * How much of each requirement has already been ordered, across every purchase order on this
     * SR order and every vendor.
     */
    private Map<String, BigDecimal> orderedByKey(String srOrderUid) {
        Map<String, BigDecimal> ordered = new LinkedHashMap<>();
        for (PurchaseOrderItem line : purchaseOrderRepository.findLinesBySrOrder(srOrderUid)) {
            ordered.merge(key(line), line.getQty(), BigDecimal::add);
        }
        return ordered;
    }

    // ------------------------------------------------------------------ cutting one

    @Transactional
    public List<PurchaseOrderResponse> create(PurchaseOrderCreateRequest request) {
        // Every SR order this request buys for, held until the transaction ends so two orders
        // cut at the same moment cannot both read the same balance and both pass the check.
        // Sorted, because two saves that overlap on two SR orders would otherwise be able to
        // take the same pair of locks in opposite orders and deadlock each other.
        List<String> srOrderUids = request.items().stream()
                .map(PurchaseOrderItemRequest::srOrderUid)
                .distinct()
                .sorted()
                .toList();
        Map<String, SROrder> srOrders = new LinkedHashMap<>();
        for (String srOrderUid : srOrderUids) {
            purchaseOrderRepository.lockSrOrder(srOrderUid)
                    .orElseThrow(() -> new ResourceNotFoundException("SR order", "uid", srOrderUid));
            srOrders.put(srOrderUid, srOrderRepository.findByUid(srOrderUid)
                    .orElseThrow(() -> new ResourceNotFoundException("SR order", "uid", srOrderUid)));
        }

        Map<String, Map<String, PoRequirementLineResponse>> bySrOrder = requirementsOf(srOrders);
        // Checked across the whole request before anything is written, not per supplier: two
        // suppliers buying the same material for the same SR order still come off the one
        // balance, so splitting the save between them cannot be a way past the limit.
        validateNotOverOrdered(request.items(), bySrOrder, srOrders);

        // one order per supplier, in the order the lines first name them
        Map<String, List<PurchaseOrderItemRequest>> byVendor = new LinkedHashMap<>();
        for (PurchaseOrderItemRequest line : request.items()) {
            byVendor.computeIfAbsent(line.vendorUid(), k -> new ArrayList<>()).add(line);
        }

        // The count is read once and then counted on in memory. Asking the database again for
        // each order would give the same answer every time, because nothing is flushed until
        // the transaction ends, and every order of the save would share a number.
        long count = purchaseOrderRepository.highestPoCount().orElse(0L);

        List<PurchaseOrderResponse> created = new ArrayList<>(byVendor.size());
        for (Map.Entry<String, List<PurchaseOrderItemRequest>> entry : byVendor.entrySet()) {
            VendorMaster vendor = findVendor(entry.getKey());
            DeliveryWindow window = deliveryWindowOf(entry.getValue(), vendor);

            PurchaseOrder po = new PurchaseOrder();
            po.setPoDate(request.poDate());
            po.setPoNo(poNo(++count, request.poDate()));
            po.setVendor(vendor);
            po.setDeliveryStartDate(window.start());
            po.setDeliveryEndDate(window.end());
            po.setPurchaseConcern(request.purchaseConcernUid() == null ? null
                    : findUser(request.purchaseConcernUid()));
            po.setDeliverTo(request.deliverToUid() == null ? null
                    : findPlantUnit(request.deliverToUid()));
            po.setRemarks(request.remarks());
            addItems(po, entry.getValue(), bySrOrder, srOrders);

            PurchaseOrder saved = purchaseOrderRepository.save(po);
            auditService.recordCreate(RESOURCE, saved.getUid(), describe(saved));
            log.info("Purchase order created: uid={}, poNo={}, srOrders={}, vendor={}, lines={}",
                    saved.getUid(), saved.getPoNo(), srOrderUids, saved.getVendor().getUid(),
                    saved.getItems().size());
            created.add(toResponse(saved));
        }
        log.info("Purchase order save finished: orders={}, srOrders={}", created.size(),
                srOrderUids.size());

        return created;
    }

    /**
     * Turns the requested lines into order lines, refusing any that would buy more of something
     * than the order needs.
     * <p>
     * Two lines of the same request asking for the same material are added together before the
     * check, so they cannot slip past it one at a time.
     */
    /**
     * What each SR order of the save still needs, kept apart: the same yarn on two SR orders is
     * two requirements with two balances, and a line comes off its own.
     */
    private Map<String, Map<String, PoRequirementLineResponse>> requirementsOf(
            Map<String, SROrder> srOrders) {
        Map<String, Map<String, PoRequirementLineResponse>> bySrOrder = new LinkedHashMap<>();
        for (SROrder srOrder : srOrders.values()) {
            Map<String, PoRequirementLineResponse> requirements = new LinkedHashMap<>();
            for (MaterialType type : MaterialType.values()) {
                requirements.putAll(requirementLines(srOrder.getUid(), type));
            }
            if (requirements.isEmpty()) {
                throw new BadRequestException("SR order " + SROrder.ION_PREFIX + srOrder.getIon()
                        + " has nothing to buy: it has no approved BOM to work from");
            }
            bySrOrder.put(srOrder.getUid(), requirements);
        }
        return bySrOrder;
    }

    /**
     * Refuses a save that would take any SR order past what it needs.
     * <p>
     * Every line of the request counts, whichever supplier it names - the balance belongs to the
     * SR order, not to the supplier, so two suppliers cannot between them buy more of something
     * than is wanted.
     */
    private static void validateNotOverOrdered(List<PurchaseOrderItemRequest> lines,
                                               Map<String, Map<String, PoRequirementLineResponse>> bySrOrder,
                                               Map<String, SROrder> srOrders) {
        Map<Asked, BigDecimal> asked = new LinkedHashMap<>();
        for (PurchaseOrderItemRequest line : lines) {
            PoRequirementLineResponse requirement = match(requirementsFor(bySrOrder, line), line);
            asked.merge(new Asked(line.srOrderUid(), keyOf(requirement)), line.qty(), BigDecimal::add);
        }

        for (Map.Entry<Asked, BigDecimal> entry : asked.entrySet()) {
            Asked key = entry.getKey();
            PoRequirementLineResponse requirement = bySrOrder.get(key.srOrderUid()).get(key.requirement());
            if (entry.getValue().compareTo(requirement.balance()) > 0) {
                SROrder srOrder = srOrders.get(key.srOrderUid());
                throw new BadRequestException(("Cannot order %s of %s on %s%s: only %s left to"
                        + " order (required %s, already ordered %s)").formatted(
                        plain(entry.getValue()), describeRequirement(requirement),
                        SROrder.ION_PREFIX, srOrder.getIon(),
                        plain(requirement.balance()), plain(requirement.required()),
                        plain(requirement.ordered())));
            }
        }
    }

    /** Turns one supplier's share of the request into the lines of its order. */
    private void addItems(PurchaseOrder po, List<PurchaseOrderItemRequest> lines,
                          Map<String, Map<String, PoRequirementLineResponse>> bySrOrder,
                          Map<String, SROrder> srOrders) {
        for (PurchaseOrderItemRequest line : lines) {
            PoRequirementLineResponse requirement = match(requirementsFor(bySrOrder, line), line);
            PurchaseOrderItem item = new PurchaseOrderItem();
            item.setSrOrder(srOrders.get(line.srOrderUid()));
            MaterialType type = MaterialType.valueOf(requirement.materialType());
            item.setMaterialType(type);
            switch (type) {
                case YARN -> item.setYarn(yarnMasterRepository.findByUid(line.materialUid())
                        .orElseThrow(() -> new ResourceNotFoundException("Yarn", "uid", line.materialUid())));
                case SUB_ITEM -> item.setSubItem(subItemMasterRepository.findByUid(line.materialUid())
                        .orElseThrow(() -> new ResourceNotFoundException("Sub item", "uid", line.materialUid())));
                case ACCESSORIES -> item.setAccessories(accessoriesMasterRepository.findByUid(line.materialUid())
                        .orElseThrow(() -> new ResourceNotFoundException("Accessory", "uid", line.materialUid())));
            }
            // taken from the requirement rather than the request, so what is stored is exactly
            // what the balance will be matched on later
            item.setColour(requirement.colour());
            item.setUnitName(requirement.unit());
            item.setPstage(line.pstageUid() == null ? null : findPstage(line.pstageUid()));
            item.setSubItemType(subItemTypeFor(type, line));
            if (item.getSubItemType() == SubItemType.JOB_WORK) {
                addJobWorkMaterials(item, line.materialUid(), line.qty());
            }
            item.setQty(line.qty());
            item.setRate(line.rate());
            item.setGstPercent(line.gstPercent());
            po.addItem(item);
        }
    }

    /** One requirement row of one SR order: what the over-ordering check adds up against. */
    private record Asked(String srOrderUid, String requirement) {
    }

    /**
     * The requirements of the SR order a line names. A line naming one the request never locked
     * is a mistake worth catching here rather than reading as an empty requirement list.
     */
    private static Map<String, PoRequirementLineResponse> requirementsFor(
            Map<String, Map<String, PoRequirementLineResponse>> bySrOrder,
            PurchaseOrderItemRequest line) {
        Map<String, PoRequirementLineResponse> requirements = bySrOrder.get(line.srOrderUid());
        if (requirements == null) {
            throw new ResourceNotFoundException("SR order", "uid", line.srOrderUid());
        }
        return requirements;
    }

    /**
     * The requirement row a requested line is filling, or a refusal naming what was asked for.
     * <p>
     * Asking for something the order does not need is a mistake worth catching: there is no
     * balance to take it from, and it would never show on the requirements screen again.
     */
    private static PoRequirementLineResponse match(Map<String, PoRequirementLineResponse> requirements,
                                                   PurchaseOrderItemRequest line) {
        for (PoRequirementLineResponse requirement : requirements.values()) {
            if (requirement.materialUid().equals(line.materialUid())
                    && Objects.equals(requirement.colour(), line.colour())
                    && Objects.equals(requirement.unit(), line.unit())) {
                return requirement;
            }
        }
        throw new BadRequestException(("This SR order does not need material %s in colour %s and"
                + " unit %s. Send the materialUid, colour and unit exactly as the requirements"
                + " call gave them.").formatted(line.materialUid(), line.colour(), line.unit()));
    }

    // ------------------------------------------------------------------ the rest

    public PurchaseOrderResponse getByUid(String uid) {
        PurchaseOrder po = findByUid(uid);
        log.info("Purchase order fetched: uid={}", uid);

        return toResponse(po);
    }

    public List<PurchaseOrderResponse> getAll() {
        List<PurchaseOrder> all = purchaseOrderRepository.findAll();
        log.info("All purchase orders fetched: count={}", all.size());

        return all.stream().map(this::toResponse).toList();
    }

    /**
     * Every purchase order cut against one SR order, whatever vendor it went to.
     */
    public List<PurchaseOrderResponse> getBySrOrderUid(String srOrderUid) {
        List<PurchaseOrder> orders = purchaseOrderRepository.findBySrOrderUid(srOrderUid);
        log.info("Purchase orders fetched by SR order: srOrderUid={}, count={}", srOrderUid, orders.size());

        return orders.stream().map(this::toResponse).toList();
    }

    public List<PurchaseOrderResponse> getByApproved(boolean approved) {
        List<PurchaseOrder> orders = purchaseOrderRepository.findByApproved(approved);
        log.info("Purchase orders fetched by approval: approved={}, count={}", approved, orders.size());

        return orders.stream().map(this::toResponse).toList();
    }

    /**
     * Marks a purchase order approved. Approving one already approved changes nothing and writes
     * no audit entry, so the button can be pressed twice.
     */
    @Transactional
    public PurchaseOrderResponse approve(String uid) {
        PurchaseOrder po = findByUid(uid);
        if (po.isApproved()) {
            return toResponse(po);
        }

        po.setApproved(true);
        auditService.recordUpdate(RESOURCE, uid, describe(po),
                List.of(new AuditChange("isApprove", false, true)));

        PurchaseOrder saved = purchaseOrderRepository.saveAndFlush(po);
        log.info("Purchase order approved: uid={}, poNo={}", uid, saved.getPoNo());

        return toResponse(saved);
    }

    /**
     * Changes the order's own fields. The SR order and the lines stay as they are - see
     * {@code PurchaseOrderUpdateRequest} for why.
     */
    @Transactional
    public PurchaseOrderResponse updateByUid(String uid, PurchaseOrderUpdateRequest request) {
        PurchaseOrder po = findByUid(uid);
        List<AuditChange> changes = ChangeTracker.changes(request, po);
        // these three are uids in the request and entities on the row, so ChangeTracker can only
        // ever see them as different; they are compared properly below
        changes.removeIf(change -> change.getFieldName().endsWith("Uid"));

        if (request.vendorUid() != null) {
            VendorMaster vendor = findVendor(request.vendorUid());
            if (!vendor.getUid().equals(po.getVendor().getUid())) {
                changes.add(new AuditChange("vendor", po.getVendor().getSupplierName(),
                        vendor.getSupplierName()));
                po.setVendor(vendor);
            }
        }
        if (request.purchaseConcernUid() != null) {
            UserMaster user = findUser(request.purchaseConcernUid());
            String currentUid = po.getPurchaseConcern() == null ? null : po.getPurchaseConcern().getUid();
            if (!user.getUid().equals(currentUid)) {
                changes.add(new AuditChange("purchaseConcern",
                        po.getPurchaseConcern() == null ? null : po.getPurchaseConcern().getUsername(),
                        user.getUsername()));
                po.setPurchaseConcern(user);
            }
        }
        if (request.deliverToUid() != null) {
            PlantUnitMaster unit = findPlantUnit(request.deliverToUid());
            String currentUid = po.getDeliverTo() == null ? null : po.getDeliverTo().getUid();
            if (!unit.getUid().equals(currentUid)) {
                changes.add(new AuditChange("deliverTo",
                        po.getDeliverTo() == null ? null : po.getDeliverTo().getPlantUnitName(),
                        unit.getPlantUnitName()));
                po.setDeliverTo(unit);
            }
        }
        if (request.poDate() != null) {
            po.setPoDate(request.poDate());
        }
        if (request.deliveryStartDate() != null) {
            po.setDeliveryStartDate(request.deliveryStartDate());
        }
        if (request.deliveryEndDate() != null) {
            po.setDeliveryEndDate(request.deliveryEndDate());
        }
        if (request.remarks() != null) {
            po.setRemarks(request.remarks());
        }
        validateDates(po.getDeliveryStartDate(), po.getDeliveryEndDate());

        if (changes.isEmpty()) {
            return toResponse(po);
        }

        auditService.recordUpdate(RESOURCE, uid, describe(po), changes);
        // flush so @PreUpdate sets lastModifiedDate before the response is built
        PurchaseOrder updated = purchaseOrderRepository.saveAndFlush(po);
        log.info("Purchase order updated: uid={}, changedFields={}", uid,
                ChangeTracker.fieldNames(changes));

        return toResponse(updated);
    }

    /**
     * Deletes a purchase order and its lines, which gives their quantities back to the balance.
     */
    @Transactional
    public void deleteByUid(String uid) {
        PurchaseOrder po = findByUid(uid);
        auditService.recordDelete(RESOURCE, uid, describe(po));
        purchaseOrderRepository.delete(po);
        log.info("Purchase order deleted: uid={}, poNo={}", uid, po.getPoNo());
    }

    // ------------------------------------------------------------------ helpers

    private PurchaseOrder findByUid(String uid) {
        return purchaseOrderRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private VendorMaster findVendor(String uid) {
        return vendorMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Vendor", "uid", uid));
    }

    private UserMaster findUser(String uid) {
        return userMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("User", "uid", uid));
    }

    private PlantUnitMaster findPlantUnit(String uid) {
        return plantUnitMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Plant unit", "uid", uid));
    }

    private PStageMaster findPstage(String uid) {
        return pstageMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Production stage", "uid", uid));
    }

    /**
     * The next purchase order number - {@code PO/2627/000001}, then {@code PO/2627/000002}.
     * <p>
     * The middle is the financial year the order falls in. The count is one past the highest
     * ever used and <strong>never starts again</strong>, not even in April: a count used once is
     * never used again, whatever year is in front of it. So the year says when the order was
     * placed, and the count is what makes the number unique.
     * <p>
     * Six digits is a minimum, not a limit. The 999999th order is followed by
     * {@code PO/2627/1000000} and the numbers simply get a digit longer, so they cannot run out
     * and leave an order unable to be cut.
     * <p>
     * Two orders created in the same instant would work out the same count. The unique index on
     * the column is what stops the second being saved, so a number is never repeated even then.
     */
    private static String poNo(long count, java.time.LocalDate poDate) {
        return PO_NO_PREFIX
                + financialYear(poDate == null ? java.time.LocalDate.now() : poDate)
                + "/" + "%06d".formatted(count);
    }

    /**
     * The financial year a date falls in, as the two years' last digits - 3 November 2026 is in
     * 2026-27, so {@code 2627}. The year turns on 1 April.
     */
    private static String financialYear(java.time.LocalDate date) {
        int startYear = date.getMonthValue() >= 4 ? date.getYear() : date.getYear() - 1;
        return "%02d%02d".formatted(startYear % 100, (startYear + 1) % 100);
    }

    /** One supplier's delivery window, taken from the lines that name it. */
    private record DeliveryWindow(java.time.LocalDate start, java.time.LocalDate end) {
    }

    /**
     * The delivery window one supplier's lines agree on.
     * <p>
     * They have to agree, because they are about to become one order with one window. Two lines
     * for the same supplier asking for different weeks is a mistake on the screen, and picking
     * one of them would hide it.
     */
    private static DeliveryWindow deliveryWindowOf(List<PurchaseOrderItemRequest> lines,
                                                   VendorMaster vendor) {
        DeliveryWindow window = new DeliveryWindow(lines.getFirst().deliveryStartDate(),
                lines.getFirst().deliveryEndDate());
        for (PurchaseOrderItemRequest line : lines) {
            if (!Objects.equals(line.deliveryStartDate(), window.start())
                    || !Objects.equals(line.deliveryEndDate(), window.end())) {
                throw new BadRequestException("Every line for " + describeVendor(vendor)
                        + " has to carry the same deliveryStartDate and deliveryEndDate, because"
                        + " they become the one order's dates");
            }
        }
        validateDates(window.start(), window.end());
        return window;
    }

    private static String describeVendor(VendorMaster vendor) {
        return vendor.getSupplierName() != null ? vendor.getSupplierName() : vendor.getUid();
    }

    private static void validateDates(java.time.LocalDate start, java.time.LocalDate end) {
        if (start != null && end != null && end.isBefore(start)) {
            throw new BadRequestException("deliveryEndDate cannot be before deliveryStartDate");
        }
    }

    /**
     * Whether a sub item line is being job worked or bought, and nothing at all on the other two.
     * <p>
     * Sending it on a yarn or accessory line is refused rather than ignored: it would read on the
     * order as though someone had decided something about it, and nobody had.
     */
    private static SubItemType subItemTypeFor(MaterialType type, PurchaseOrderItemRequest line) {
        if (line.subItemType() == null) {
            return null;
        }
        if (type != MaterialType.SUB_ITEM) {
            throw new BadRequestException("subItemType is only for a sub item, not for "
                    + type.name().toLowerCase(Locale.ROOT).replace('_', ' '));
        }
        return SubItemType.valueOf(line.subItemType().trim().toUpperCase(Locale.ROOT));
    }

    /**
     * Writes down the raw material going out with a job work line: what the sub item is made of,
     * times how many are being made, as the BOM stood when it was last approved.
     * <p>
     * Kept rather than worked out again later, so revising the BOM afterwards cannot change what
     * was promised to a job worker.
     */
    private void addJobWorkMaterials(PurchaseOrderItem item, String subItemUid, BigDecimal qty) {
        SubItemBom bom = subItemBomRepository.findBySubItemUid(subItemUid).orElse(null);
        if (bom == null || approvedLinesOf(bom).isEmpty()) {
            throw new BadRequestException("Cannot send " + item.materialName()
                    + " out for job work: it has no approved BOM, so there is nothing to say what"
                    + " material to send");
        }

        int order = 0;
        for (ApprovedBomLine line : approvedLinesOf(bom)) {
            PurchaseOrderItemMaterial material = new PurchaseOrderItemMaterial();
            material.setMaterialType(MaterialType.valueOf(line.getMaterialType()));
            if (material.getMaterialType() == MaterialType.YARN) {
                material.setYarn(yarnMasterRepository.findByUid(line.getMaterialUid()).orElse(null));
            } else {
                material.setSubItem(subItemMasterRepository.findByUid(line.getMaterialUid()).orElse(null));
            }
            material.setMaterialName(line.getMaterialName());
            material.setColour(line.getColour());
            material.setUnitName(line.getUnitName());
            material.setStage(line.getStage());
            material.setQty(MaterialLines.required(line.getUnitQty(), line.getWaste(), qty));
            material.setLineOrder(order++);
            item.addMaterial(material);
        }
    }

    private static MaterialType parseMaterialType(String materialType) {
        if (materialType == null) {
            return MaterialType.YARN;
        }
        try {
            return MaterialType.valueOf(materialType.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("materialType must be YARN, SUB_ITEM or ACCESSORIES");
        }
    }

    private static String key(String materialType, String materialUid, String colour, String unit) {
        return RequirementKey.of(materialType, materialUid, colour, unit);
    }

    private static String key(PurchaseOrderItem line) {
        return RequirementKey.of(line);
    }

    private static String keyOf(PoRequirementLineResponse requirement) {
        return RequirementKey.of(requirement.materialType(), requirement.materialUid(),
                requirement.colour(), requirement.unit());
    }

    // ------------------------------------------------------------------ building the response

    private PurchaseOrderResponse toResponse(PurchaseOrder po) {
        List<PurchaseOrderItemResponse> items = new ArrayList<>(po.getItems().size());
        BigDecimal amount = BigDecimal.ZERO;
        BigDecimal gstAmount = BigDecimal.ZERO;

        for (PurchaseOrderItem line : po.getItems()) {
            BigDecimal lineAmount = money(nullToZero(line.getQty()).multiply(nullToZero(line.getRate())));
            BigDecimal lineGst = money(lineAmount.multiply(nullToZero(line.getGstPercent()))
                    .divide(HUNDRED, MONEY_SCALE, RoundingMode.HALF_UP));
            amount = amount.add(lineAmount);
            gstAmount = gstAmount.add(lineGst);

            SROrder lineSr = line.getSrOrder();
            items.add(new PurchaseOrderItemResponse(
                    line.getUid(), lineSr.getUid(), SROrder.ION_PREFIX + lineSr.getIon(),
                    lineSr.getBuyerOrderNo(), line.materialName(), line.materialUid(),
                    line.getMaterialType().name(), line.getColour(), line.getUnitName(),
                    line.getPstage() == null ? null : line.getPstage().getPstageName(),
                    line.getPstage() == null ? null : line.getPstage().getUid(),
                    line.getSubItemType() == null ? null : line.getSubItemType().name(),
                    qty(line.getQty()), line.getRate(), line.getGstPercent(),
                    lineAmount, lineGst, lineAmount.add(lineGst),
                    materialsOf(line)));
        }

        List<String> srNos = items.stream().map(PurchaseOrderItemResponse::srNo).distinct().toList();
        VendorMaster vendor = po.getVendor();
        return new PurchaseOrderResponse(
                po.getId(), po.getUid(), po.getPoNo(), srNos,
                vendor.getSupplierName(), vendor.getUid(), vendor.getCode(),
                po.getPoDate(), po.getDeliveryStartDate(), po.getDeliveryEndDate(),
                po.getPurchaseConcern() == null ? null : po.getPurchaseConcern().getUsername(),
                po.getPurchaseConcern() == null ? null : po.getPurchaseConcern().getUid(),
                po.getDeliverTo() == null ? null : po.getDeliverTo().getPlantUnitName(),
                po.getDeliverTo() == null ? null : po.getDeliverTo().getUid(),
                po.getRemarks(), po.isApproved(), items,
                amount, gstAmount, amount.add(gstAmount),
                po.getCreatedDate().orElse(null), po.getLastModifiedDate().orElse(null));
    }

    private static List<PurchaseOrderItemMaterialResponse> materialsOf(PurchaseOrderItem line) {
        return line.getMaterials().stream()
                .map(material -> new PurchaseOrderItemMaterialResponse(
                        material.getUid(), material.getMaterialName(),
                        material.getYarn() != null ? material.getYarn().getUid()
                                : material.getSubItem() == null ? null : material.getSubItem().getUid(),
                        material.getMaterialType().name(), material.getColour(),
                        material.getUnitName(), material.getStage(),
                        line.materialName(), qty(material.getQty())))
                .toList();
    }

    // "PO88 / Acme Yarns" - enough to know which order an audit entry belongs to
    private static String describe(PurchaseOrder po) {
        String vendor = po.getVendor().getSupplierName() != null
                ? po.getVendor().getSupplierName()
                : po.getVendor().getUid();
        return (po.getPoNo() == null ? po.getUid() : po.getPoNo()) + " / " + vendor;
    }

    private static String describeRequirement(PoRequirementLineResponse requirement) {
        StringBuilder text = new StringBuilder(requirement.material());
        if (requirement.colour() != null) {
            text.append(" (").append(requirement.colour()).append(')');
        }
        if (requirement.unit() != null) {
            text.append(' ').append(requirement.unit());
        }
        return text.toString();
    }

    private static BigDecimal nullToZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static BigDecimal qty(BigDecimal value) {
        return nullToZero(value).setScale(QTY_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    private static String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }
}
