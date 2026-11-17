package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.Bom;
import D.A.P.ERP.entity.BuyerMaster;
import D.A.P.ERP.entity.PStageMaster;
import D.A.P.ERP.entity.PlantUnitMaster;
import D.A.P.ERP.entity.ProductionOrder;
import D.A.P.ERP.entity.ProductionOrderItem;
import D.A.P.ERP.entity.ProductionOrderItemMaterial;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.SROrder;
import D.A.P.ERP.entity.SROrderApprovedItem;
import D.A.P.ERP.entity.SkuPstage;
import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.entity.VendorMaster;
import D.A.P.ERP.enums.BomType;
import D.A.P.ERP.enums.MaterialType;
import D.A.P.ERP.enums.ProductionPoType;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.payload.request.ProductionOrderCreateRequest;
import D.A.P.ERP.payload.request.ProductionOrderItemRequest;
import D.A.P.ERP.payload.request.ProductionOrderUpdateRequest;
import D.A.P.ERP.payload.response.MaterialLineResponse;
import D.A.P.ERP.payload.response.ProductionBomLineResponse;
import D.A.P.ERP.payload.response.ProductionOrderItemMaterialResponse;
import D.A.P.ERP.payload.response.ProductionOrderItemResponse;
import D.A.P.ERP.payload.response.ProductionOrderResponse;
import D.A.P.ERP.payload.response.ProductionPlanResponse;
import D.A.P.ERP.payload.response.ProductionPlanSkuResponse;
import D.A.P.ERP.payload.response.ProductionPlanStageResponse;
import D.A.P.ERP.payload.response.ProductionSrOptionResponse;
import D.A.P.ERP.repo.AccessoriesMasterRepository;
import D.A.P.ERP.repo.BomRepository;
import D.A.P.ERP.repo.BuyerMasterRepository;
import D.A.P.ERP.repo.PStageMasterRepository;
import D.A.P.ERP.repo.PlantUnitMasterRepository;
import D.A.P.ERP.repo.ProductionOrderRepository;
import D.A.P.ERP.repo.SROrderRepository;
import D.A.P.ERP.repo.SubItemMasterRepository;
import D.A.P.ERP.repo.UserMasterRepository;
import D.A.P.ERP.repo.VendorMasterRepository;
import D.A.P.ERP.repo.YarnMasterRepository;
import D.A.P.ERP.utils.ChangeTracker;
import D.A.P.ERP.utils.MaterialLines;
import D.A.P.ERP.utils.SkuImageUrl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Giving out the work an SR order needs doing, a production stage at a time.
 * <p>
 * This is the other half of {@link PurchaseOrderService}. That one buys the material; this one
 * hands the material, or the money, to whoever does the weaving, the washing or the finishing.
 * The screen works in three steps and so does this class:
 * <ol>
 *   <li>pick a buyer, and {@link #getSrOrdersByBuyer} offers that buyer's approved SR orders;</li>
 *   <li>pick one, and {@link #getPlan} gives every SKU on it, every stage each SKU runs through,
 *       how many pieces are still to be given out at that stage, and what one piece takes
 *       there;</li>
 *   <li>put a quantity and a rate against the SKUs and {@link #create} cuts one order for the
 *       lot.</li>
 * </ol>
 * <p>
 * Three things follow from how it is used, and all three are enforced here:
 * <ul>
 *   <li><strong>One order, one vendor, one stage.</strong> Weaving given to two vendors is two
 *       orders. Weaving and washing given to one vendor is also two, because the material that
 *       goes out with each is different.</li>
 *   <li><strong>Split over time.</strong> An order need not cover every SKU, nor all of any one.
 *       Give out 40 of the 84 today and 44 shows as left tomorrow.</li>
 *   <li><strong>Never more than was ordered.</strong> A line is refused if it would take the
 *       pieces given out at a stage past what the SR order was approved for, counting what other
 *       production orders have already taken.</li>
 * </ul>
 * <p>
 * Nothing about ordered, given or balance is stored, for the same reason it is not on the
 * purchase side: it would be a second answer to a question that already has one, and it would go
 * stale the moment an SR order was approved again.
 * <p>
 * What <em>is</em> stored is the raw material that leaves the stores with the order - see
 * {@link #addMaterials}. That is a promise made to a vendor on a day, and revising a BOM
 * afterwards must not change it.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductionOrderService extends BaseService {

    private static final String RESOURCE = "Production order";
    private static final int QTY_SCALE = 4;
    private static final int MONEY_SCALE = 2;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /**
     * In front of every production order number. One letter longer than the purchase order's
     * {@code PO/}, which is what keeps the two series apart: the counts are their own, and
     * neither ever reads a number belonging to the other.
     */
    private static final String PO_NO_PREFIX = "PPO/";

    private final ProductionOrderRepository productionOrderRepository;
    private final SROrderRepository srOrderRepository;
    private final BuyerMasterRepository buyerMasterRepository;
    private final VendorMasterRepository vendorMasterRepository;
    private final UserMasterRepository userMasterRepository;
    private final PlantUnitMasterRepository plantUnitMasterRepository;
    private final PStageMasterRepository pstageMasterRepository;
    private final BomRepository bomRepository;
    private final YarnMasterRepository yarnMasterRepository;
    private final SubItemMasterRepository subItemMasterRepository;
    private final AccessoriesMasterRepository accessoriesMasterRepository;
    private final AuditService auditService;

    // ------------------------------------------------------------------ step one: the SR orders

    /**
     * One buyer's SR orders, with just enough on each to choose one and to show the dates beside
     * the choice.
     * <p>
     * Only orders that have ever been approved are listed. One edited since is listed with the
     * figures that were last signed off, not the edited ones; one never approved is not listed at
     * all, because nothing can be given out for an order nobody has agreed to yet.
     */
    public List<ProductionSrOptionResponse> getSrOrdersByBuyer(String buyerUid) {
        BuyerMaster buyer = buyerMasterRepository.findByUid(buyerUid)
                .orElseThrow(() -> new ResourceNotFoundException("Buyer", "uid", buyerUid));

        List<ProductionSrOptionResponse> orders =
                srOrderRepository.findByEverApprovedAndBuyerUid(true, buyerUid).stream()
                        .map(order -> new ProductionSrOptionResponse(
                                order.getUid(),
                                SROrder.ION_PREFIX + order.getIon(),
                                order.getBuyerOrderNo(),
                                order.getOrderDate(),
                                order.getExFactory(),
                                order.getDeliveryBy(),
                                styles(order),
                                orderQty(order)))
                        .toList();
        log.info("Production SR orders fetched: buyerUid={}, buyer={}, count={}", buyerUid,
                buyer.getBuyerName(), orders.size());

        return orders;
    }

    // ------------------------------------------------------------------ step two: what is left

    /**
     * Every SKU on one SR order, every stage each runs through, and what each stage takes.
     *
     * @param pstageUid narrows it to one stage. Left out, every stage comes back, so changing
     *                  the stage on the screen needs no second call.
     */
    public ProductionPlanResponse getPlan(String srOrderUid, String pstageUid) {
        SROrder order = srOrderRepository.findByUid(srOrderUid)
                .orElseThrow(() -> new ResourceNotFoundException("SR order", "uid", srOrderUid));

        // the lines as they were last approved, which is what the figures are worked out from.
        // An order never approved has none, and comes back with no SKUs at all.
        List<SROrderApprovedItem> approvedItems = order.getApprovedItems();

        // The same SKU can be on an order twice. Production does not care which line a piece came
        // from - it is the same thing being made on the same stages - so the quantities are added
        // up per SKU and the screen gets one row for it, which is what it draws.
        Map<String, SKUMaster> skuByUid = new LinkedHashMap<>();
        Map<String, BigDecimal> qtyBySku = new LinkedHashMap<>();
        Map<String, BomType> bomTypeBySku = new LinkedHashMap<>();
        for (SROrderApprovedItem item : approvedItems) {
            String uid = item.getSku().getUid();
            skuByUid.putIfAbsent(uid, item.getSku());
            qtyBySku.merge(uid, nullToZero(item.getQty()), BigDecimal::add);
            if (item.getBomType() != null) {
                bomTypeBySku.putIfAbsent(uid, item.getBomType());
            }
        }

        // every BOM of every SKU on the order, in one query rather than one per line
        Map<String, List<Bom>> bomsBySku = new LinkedHashMap<>();
        if (!skuByUid.isEmpty()) {
            for (Bom bom : bomRepository.findBySkuUidIn(List.copyOf(skuByUid.keySet()))) {
                bomsBySku.computeIfAbsent(bom.getSku().getUid(), k -> new ArrayList<>()).add(bom);
            }
        }

        Map<String, BigDecimal> given = givenByStage(srOrderUid);

        List<ProductionPlanSkuResponse> skus = new ArrayList<>(skuByUid.size());
        for (Map.Entry<String, SKUMaster> entry : skuByUid.entrySet()) {
            String skuUid = entry.getKey();
            SKUMaster sku = entry.getValue();
            BomType bomType = bomTypeBySku.get(skuUid);
            Bom bom = chosenBom(bomsBySku.getOrDefault(skuUid, List.of()), bomType);
            BigDecimal orderQty = qtyBySku.getOrDefault(skuUid, BigDecimal.ZERO);

            // what one piece takes, with the waste already in it, so the screen multiplies by the
            // pieces and nothing further has to be added. Sub items are left unopened on purpose:
            // at a stage we hand over the sub item itself, not the yarn it was made from.
            List<MaterialLineResponse> perPiece = MaterialLines.of(bom, BigDecimal.ONE);

            List<ProductionPlanStageResponse> stages = new ArrayList<>();
            for (SkuPstage stage : sku.getPstages()) {
                PStageMaster pstage = stage.getPstage();
                if (pstageUid != null && !pstageUid.equals(pstage.getUid())) {
                    continue;
                }
                BigDecimal alreadyGiven = given.getOrDefault(
                        stageKey(skuUid, pstage.getUid()), BigDecimal.ZERO);
                stages.add(new ProductionPlanStageResponse(
                        pstage.getUid(), pstage.getPstageName(), stage.getSequence(),
                        qty(orderQty), qty(alreadyGiven),
                        // an SR order cut back after work was given out can leave more given than
                        // ordered; the balance is nothing left rather than a negative number
                        qty(orderQty.subtract(alreadyGiven).max(BigDecimal.ZERO)),
                        materialsAt(perPiece, pstage.getPstageName())));
            }

            skus.add(new ProductionPlanSkuResponse(
                    skuUid, sku.getItemCode(), sku.getStyleName(), sku.getBarcodeNo(),
                    sku.getColour() == null ? null : sku.getColour().getColourName(),
                    sku.getSize() == null ? null : sku.getSize().getSizeName(),
                    sku.getImage() == null ? null : sku.getImage().getImagePath(),
                    sku.getImage() == null ? null : SkuImageUrl.of(skuUid),
                    qty(orderQty),
                    bomType == null ? null : bomType.name(),
                    bom != null && bom.isStatus(),
                    stages));
        }

        log.info("Production plan fetched: srOrderUid={}, pstageUid={}, skus={}", srOrderUid,
                pstageUid, skus.size());

        return new ProductionPlanResponse(
                order.getUid(), SROrder.ION_PREFIX + order.getIon(), order.getBuyerOrderNo(),
                order.getBuyer().getUid(), order.getBuyer().getBuyerCode(),
                order.getBuyer().getBuyerName(), order.getOrderDate(), order.getExFactory(),
                order.getDeliveryBy(), skus.size(), orderQty(order), skus);
    }

    /**
     * The BOM lines standing at one stage, as that stage's part of the recipe.
     * <p>
     * Matched on the stage's name rather than on a link, because the approved copy of a BOM keeps
     * the stage as text - which is the whole point of a copy, and means a stage renamed after
     * approval simply stops matching until the BOM is approved again. A line with no stage on it
     * belongs to no stage and so appears under none: it cannot be given out with work that nobody
     * said it was for.
     */
    private static List<ProductionBomLineResponse> materialsAt(List<MaterialLineResponse> perPiece,
                                                               String pstageName) {
        List<ProductionBomLineResponse> lines = new ArrayList<>();
        for (MaterialLineResponse line : perPiece) {
            if (line.stage() == null || !line.stage().trim().equalsIgnoreCase(pstageName.trim())) {
                continue;
            }
            lines.add(new ProductionBomLineResponse(
                    line.material(), line.materialUid(), line.materialType(), line.colour(),
                    line.size(), line.unit(), line.stage(), line.reqdQty()));
        }
        return lines;
    }

    /**
     * How many pieces have already been given out, per SKU and per stage, across every production
     * order cut against one SR order.
     * <p>
     * Pending orders count, the same way they do on the purchase side: pieces already committed
     * to a vendor are not available to commit again. Deleting the order is what gives them back.
     */
    private Map<String, BigDecimal> givenByStage(String srOrderUid) {
        Map<String, BigDecimal> given = new LinkedHashMap<>();
        for (ProductionOrderItem line : productionOrderRepository.findLinesBySrOrder(srOrderUid)) {
            given.merge(stageKey(line.getSku().getUid(),
                            line.getProductionOrder().getPstage().getUid()),
                    nullToZero(line.getQty()), BigDecimal::add);
        }
        return given;
    }

    /** What makes one balance different from another: a SKU at a stage. */
    private static String stageKey(String skuUid, String pstageUid) {
        return skuUid + "|" + pstageUid;
    }

    /**
     * The BOM a SKU is made to - the type the SR order was approved with.
     * <p>
     * A SKU approved without one had no BOM at the time. Nothing was signed off for it, so there
     * is nothing an edit could move, and its most recent BOM is used if one has been made since.
     * This is the same rule {@link MaterialRequirementService} follows, so the two screens never
     * read different recipes for the same SKU.
     */
    private static Bom chosenBom(List<Bom> boms, BomType bomType) {
        if (bomType != null) {
            return boms.stream()
                    .filter(bom -> bom.getType() == bomType)
                    .findFirst()
                    .orElse(null);
        }
        return boms.stream().max(Comparator.comparing(Bom::getId)).orElse(null);
    }

    // ------------------------------------------------------------------ step three: cutting one

    /**
     * Cuts the one order a save asks for.
     * <p>
     * One save is one order with one number, because the screen carries one vendor. Every line is
     * checked against the stage's balance before anything is written, and the whole save is
     * refused if any line would take it past what was ordered.
     */
    @Transactional
    public ProductionOrderResponse create(ProductionOrderCreateRequest request) {
        ProductionPoType type = parseType(request.type());
        PStageMaster pstage = findPstage(request.pstageUid());
        VendorMaster vendor = findVendor(request.vendorUid());

        // Every SR order this save gives out for, held until the transaction ends so two orders
        // cut at the same moment cannot both read the same balance and both pass the check.
        // Sorted, because two saves that overlap on two SR orders would otherwise be able to take
        // the same pair of locks in opposite orders and deadlock each other.
        List<String> srOrderUids = request.items().stream()
                .map(ProductionOrderItemRequest::srOrderUid)
                .distinct()
                .sorted()
                .toList();
        Map<String, SROrder> srOrders = new LinkedHashMap<>();
        for (String srOrderUid : srOrderUids) {
            productionOrderRepository.lockSrOrder(srOrderUid)
                    .orElseThrow(() -> new ResourceNotFoundException("SR order", "uid", srOrderUid));
            srOrders.put(srOrderUid, srOrderRepository.findByUid(srOrderUid)
                    .orElseThrow(() -> new ResourceNotFoundException("SR order", "uid", srOrderUid)));
        }

        // what each SR order has left at this stage, read after the lock so it cannot move under us
        Map<String, ProductionPlanResponse> plans = new LinkedHashMap<>();
        for (String srOrderUid : srOrderUids) {
            plans.put(srOrderUid, getPlan(srOrderUid, pstage.getUid()));
        }
        validateNotOverGiven(request.items(), pstage, plans, srOrders);

        // The count is read once and counted on in memory, the same way the purchase side does
        // it: nothing is flushed until the transaction ends, so asking again would give the same
        // answer.
        long count = productionOrderRepository.highestPoCount().orElse(0L) + 1;

        ProductionOrder po = new ProductionOrder();
        po.setPoNo(poNo(count, request.poDate()));
        po.setPoDate(request.poDate());
        po.setVendor(vendor);
        po.setPstage(pstage);
        po.setType(type);
        po.setDeliveryDate(request.deliveryDate());
        po.setPurchaseConcern(request.purchaseConcernUid() == null ? null
                : findUser(request.purchaseConcernUid()));
        po.setDeliverTo(request.deliverToUid() == null ? null
                : findPlantUnit(request.deliverToUid()));
        po.setRemarks(request.remarks());
        addItems(po, request.items(), type, pstage, plans, srOrders);

        ProductionOrder saved = productionOrderRepository.save(po);
        auditService.recordCreate(RESOURCE, saved.getUid(), describe(saved));
        log.info("Production order created: uid={}, poNo={}, stage={}, type={}, vendor={},"
                        + " srOrders={}, lines={}", saved.getUid(), saved.getPoNo(),
                pstage.getPstageName(), type, vendor.getUid(), srOrderUids, saved.getItems().size());

        return toResponse(saved);
    }

    /**
     * Refuses a save that would give out more of anything than the SR order has left at this
     * stage.
     * <p>
     * Two lines of one save naming the same SKU are added together before the check, so they
     * cannot slip past it one at a time.
     */
    private static void validateNotOverGiven(List<ProductionOrderItemRequest> lines,
                                             PStageMaster pstage,
                                             Map<String, ProductionPlanResponse> plans,
                                             Map<String, SROrder> srOrders) {
        Map<String, BigDecimal> asked = new LinkedHashMap<>();
        for (ProductionOrderItemRequest line : lines) {
            // looking the stage up here as well as below is what turns a SKU that is not on the
            // order, or not at this stage, into a refusal before anything is added up
            stageOf(plans, pstage, line);
            asked.merge(stageKey(line.srOrderUid(), line.skuUid()), line.qty(), BigDecimal::add);
        }

        for (ProductionOrderItemRequest line : lines) {
            BigDecimal wanted = asked.remove(stageKey(line.srOrderUid(), line.skuUid()));
            if (wanted == null) {
                // a second line for the same SKU; the first one carried the whole total
                continue;
            }
            ProductionPlanStageResponse stage = stageOf(plans, pstage, line);
            if (wanted.compareTo(stage.balance()) > 0) {
                SROrder srOrder = srOrders.get(line.srOrderUid());
                ProductionPlanSkuResponse sku = skuOf(plans, line);
                throw new BadRequestException(("Cannot give out %s pieces of %s at %s on %s%s:"
                        + " only %s left (ordered %s, already given %s)").formatted(
                        plain(wanted), describeSku(sku), pstage.getPstageName(),
                        SROrder.ION_PREFIX, srOrder.getIon(),
                        plain(stage.balance()), plain(stage.orderQty()), plain(stage.given())));
            }
        }
    }

    /** Turns the requested lines into the order's lines. */
    private void addItems(ProductionOrder po, List<ProductionOrderItemRequest> lines,
                          ProductionPoType type, PStageMaster pstage,
                          Map<String, ProductionPlanResponse> plans,
                          Map<String, SROrder> srOrders) {
        int order = 0;
        for (ProductionOrderItemRequest line : lines) {
            ProductionPlanSkuResponse planSku = skuOf(plans, line);
            ProductionPlanStageResponse stage = stageOf(plans, pstage, line);
            SROrder srOrder = srOrders.get(line.srOrderUid());

            ProductionOrderItem item = new ProductionOrderItem();
            item.setSrOrder(srOrder);
            item.setSku(findSku(line.skuUid(), srOrder));
            item.setQty(line.qty());
            item.setRate(line.rate());
            item.setGstPercent(line.gstPercent());
            item.setLineOrder(order++);
            if (type.sendsRawMaterial()) {
                addMaterials(item, planSku, stage, line.qty(), type, pstage);
            }
            po.addItem(item);
        }
    }

    /**
     * Writes down the raw material going out with one line: what the SKU takes at this stage,
     * times the pieces being given out, as the BOM stood when it was last approved.
     * <p>
     * Kept rather than worked out again later, so revising the BOM afterwards cannot change what
     * was handed to a vendor. It is the screen's own number multiplied - the quantity per piece
     * the plan gave back, times the pieces - so the panel someone looked at and the order that
     * was saved agree to the last digit.
     * <p>
     * A stage with nothing against it in the BOM is allowed and saves no material: plenty of
     * stages are pure labour. A SKU with no approved BOM at all is refused, because then nobody
     * has said what should go out and guessing is worse than stopping.
     */
    private void addMaterials(ProductionOrderItem item, ProductionPlanSkuResponse planSku,
                              ProductionPlanStageResponse stage, BigDecimal pieces,
                              ProductionPoType type, PStageMaster pstage) {
        if (!planSku.bomApproved()) {
            throw new BadRequestException("Cannot give out " + describeSku(planSku) + " as "
                    + type.name().toLowerCase(Locale.ROOT).replace('_', ' ')
                    + ": it has no approved BOM, so there is nothing to say what material to send");
        }
        if (stage.materials().isEmpty()) {
            log.info("Production order line carries no material: sku={}, stage={}, type={}",
                    planSku.itemCode(), pstage.getPstageName(), type);
            return;
        }

        int order = 0;
        for (ProductionBomLineResponse line : stage.materials()) {
            MaterialType materialType = MaterialType.valueOf(line.materialType());
            ProductionOrderItemMaterial material = new ProductionOrderItemMaterial();
            material.setMaterialType(materialType);
            // the name is already copied in, so a master that has since been deleted leaves the
            // row readable rather than stopping the save
            switch (materialType) {
                case YARN -> material.setYarn(
                        yarnMasterRepository.findByUid(line.materialUid()).orElse(null));
                case SUB_ITEM -> material.setSubItem(
                        subItemMasterRepository.findByUid(line.materialUid()).orElse(null));
                case ACCESSORIES -> material.setAccessories(
                        accessoriesMasterRepository.findByUid(line.materialUid()).orElse(null));
            }
            material.setMaterialName(line.material());
            material.setColour(line.colour());
            material.setSize(line.size());
            material.setUnitName(line.unit());
            material.setStage(pstage.getPstageName());
            material.setQty(qty(line.unitQty().multiply(pieces)));
            material.setLineOrder(order++);
            item.addMaterial(material);
        }
    }

    /**
     * The SKU a requested line names, as the plan listed it. One the SR order was not approved
     * for is a mistake worth catching here: there is no balance to take it from, and it would
     * never show on the screen again.
     */
    private static ProductionPlanSkuResponse skuOf(Map<String, ProductionPlanResponse> plans,
                                                   ProductionOrderItemRequest line) {
        ProductionPlanResponse plan = plans.get(line.srOrderUid());
        if (plan == null) {
            throw new ResourceNotFoundException("SR order", "uid", line.srOrderUid());
        }
        return plan.skus().stream()
                .filter(sku -> sku.skuUid().equals(line.skuUid()))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("SR order " + plan.srNo()
                        + " has no approved line for SKU " + line.skuUid()
                        + ", so nothing can be given out for it"));
    }

    /**
     * The stage entry of that SKU. A SKU that does not run through the order's stage is refused
     * rather than given a balance of its own: the stages are what says how the thing is made.
     */
    private static ProductionPlanStageResponse stageOf(Map<String, ProductionPlanResponse> plans,
                                                       PStageMaster pstage,
                                                       ProductionOrderItemRequest line) {
        ProductionPlanSkuResponse sku = skuOf(plans, line);
        return sku.pstages().stream()
                .filter(stage -> stage.pstageUid().equals(pstage.getUid()))
                .findFirst()
                .orElseThrow(() -> new BadRequestException(describeSku(sku)
                        + " does not go through " + pstage.getPstageName()
                        + ", so no work can be given out for it at that stage"));
    }

    // ------------------------------------------------------------------ the rest

    public ProductionOrderResponse getByUid(String uid) {
        ProductionOrder po = findByUid(uid);
        log.info("Production order fetched: uid={}", uid);

        return toResponse(po);
    }

    public List<ProductionOrderResponse> getAll() {
        List<ProductionOrder> all = productionOrderRepository.findAll();
        log.info("All production orders fetched: count={}", all.size());

        return all.stream().map(this::toResponse).toList();
    }

    /** Every production order cut against one SR order, whatever vendor or stage. */
    public List<ProductionOrderResponse> getBySrOrderUid(String srOrderUid) {
        List<ProductionOrder> orders = productionOrderRepository.findBySrOrderUid(srOrderUid);
        log.info("Production orders fetched by SR order: srOrderUid={}, count={}", srOrderUid,
                orders.size());

        return orders.stream().map(this::toResponse).toList();
    }

    public List<ProductionOrderResponse> getByApproved(boolean approved) {
        List<ProductionOrder> orders = productionOrderRepository.findByApproved(approved);
        log.info("Production orders fetched by approval: approved={}, count={}", approved,
                orders.size());

        return orders.stream().map(this::toResponse).toList();
    }

    /**
     * Marks a production order approved. Approving one already approved changes nothing and
     * writes no audit entry, so the button can be pressed twice.
     */
    @Transactional
    public ProductionOrderResponse approve(String uid) {
        ProductionOrder po = findByUid(uid);
        if (po.isApproved()) {
            return toResponse(po);
        }

        po.setApproved(true);
        auditService.recordUpdate(RESOURCE, uid, describe(po),
                List.of(new AuditChange("isApprove", false, true)));

        ProductionOrder saved = productionOrderRepository.saveAndFlush(po);
        log.info("Production order approved: uid={}, poNo={}", uid, saved.getPoNo());

        return toResponse(saved);
    }

    /**
     * Changes the order's own fields. The stage, the type and the lines stay as they are - see
     * {@code ProductionOrderUpdateRequest} for why.
     */
    @Transactional
    public ProductionOrderResponse updateByUid(String uid, ProductionOrderUpdateRequest request) {
        ProductionOrder po = findByUid(uid);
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
            String currentUid = po.getPurchaseConcern() == null ? null
                    : po.getPurchaseConcern().getUid();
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
        if (request.deliveryDate() != null) {
            po.setDeliveryDate(request.deliveryDate());
        }
        if (request.remarks() != null) {
            po.setRemarks(request.remarks());
        }

        if (changes.isEmpty()) {
            return toResponse(po);
        }

        auditService.recordUpdate(RESOURCE, uid, describe(po), changes);
        // flush so @PreUpdate sets lastModifiedDate before the response is built
        ProductionOrder updated = productionOrderRepository.saveAndFlush(po);
        log.info("Production order updated: uid={}, changedFields={}", uid,
                ChangeTracker.fieldNames(changes));

        return toResponse(updated);
    }

    /**
     * Deletes a production order and its lines, which gives their pieces back to the balance.
     */
    @Transactional
    public void deleteByUid(String uid) {
        ProductionOrder po = findByUid(uid);
        auditService.recordDelete(RESOURCE, uid, describe(po));
        productionOrderRepository.delete(po);
        log.info("Production order deleted: uid={}, poNo={}", uid, po.getPoNo());
    }

    // ------------------------------------------------------------------ helpers

    private ProductionOrder findByUid(String uid) {
        return productionOrderRepository.findByUid(uid)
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
     * The SKU entity behind a line, taken from the SR order's own approved lines rather than
     * fetched on its own, so no query is needed and the SKU is certainly one the order carries.
     */
    private static SKUMaster findSku(String skuUid, SROrder srOrder) {
        return srOrder.getApprovedItems().stream()
                .map(SROrderApprovedItem::getSku)
                .filter(sku -> sku.getUid().equals(skuUid))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("SKU", "uid", skuUid));
    }

    private static ProductionPoType parseType(String type) {
        if (type == null) {
            throw new BadRequestException(
                    "type must be JOB_WORK, PURCHASE or PURCHASE_WITH_RAW_MATERIAL");
        }
        try {
            return ProductionPoType.valueOf(type.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException(
                    "type must be JOB_WORK, PURCHASE or PURCHASE_WITH_RAW_MATERIAL");
        }
    }

    /**
     * The next production order number - {@code PPO/2627/000001}, then {@code PPO/2627/000002}.
     * <p>
     * The middle is the financial year the order falls in. The count is one past the highest ever
     * used and <strong>never starts again</strong>, not even in April: a count used once is never
     * used again, whatever year is in front of it.
     * <p>
     * Six digits is a minimum, not a limit. The 999999th order is followed by
     * {@code PPO/2627/1000000} and the numbers simply get a digit longer, so they cannot run out
     * and leave an order unable to be cut.
     * <p>
     * Two orders created in the same instant would work out the same count. The unique index on
     * the column is what stops the second being saved, so a number is never repeated even then.
     */
    private static String poNo(long count, LocalDate poDate) {
        return PO_NO_PREFIX
                + financialYear(poDate == null ? LocalDate.now() : poDate)
                + "/" + "%06d".formatted(count);
    }

    /**
     * The financial year a date falls in, as the two years' last digits - 3 November 2026 is in
     * 2026-27, so {@code 2627}. The year turns on 1 April.
     */
    private static String financialYear(LocalDate date) {
        int startYear = date.getMonthValue() >= 4 ? date.getYear() : date.getYear() - 1;
        return "%02d%02d".formatted(startYear % 100, (startYear + 1) % 100);
    }

    // both of these count the approved copy, so the header agrees with the lines below it
    private static int styles(SROrder order) {
        return (int) order.getApprovedItems().stream()
                .map(item -> item.getSku().getUid())
                .distinct()
                .count();
    }

    private static BigDecimal orderQty(SROrder order) {
        return order.getApprovedItems().stream()
                .map(SROrderApprovedItem::getQty)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // ------------------------------------------------------------------ building the response

    private ProductionOrderResponse toResponse(ProductionOrder po) {
        List<ProductionOrderItemResponse> items = new ArrayList<>(po.getItems().size());
        BigDecimal pieces = BigDecimal.ZERO;
        BigDecimal amount = BigDecimal.ZERO;
        BigDecimal gstAmount = BigDecimal.ZERO;

        for (ProductionOrderItem line : po.getItems()) {
            BigDecimal lineAmount = money(nullToZero(line.getQty())
                    .multiply(nullToZero(line.getRate())));
            BigDecimal lineGst = money(lineAmount.multiply(nullToZero(line.getGstPercent()))
                    .divide(HUNDRED, MONEY_SCALE, RoundingMode.HALF_UP));
            pieces = pieces.add(nullToZero(line.getQty()));
            amount = amount.add(lineAmount);
            gstAmount = gstAmount.add(lineGst);

            SROrder lineSr = line.getSrOrder();
            SKUMaster sku = line.getSku();
            items.add(new ProductionOrderItemResponse(
                    line.getUid(), lineSr.getUid(), SROrder.ION_PREFIX + lineSr.getIon(),
                    lineSr.getBuyerOrderNo(), sku.getUid(), sku.getItemCode(), sku.getStyleName(),
                    sku.getColour() == null ? null : sku.getColour().getColourName(),
                    sku.getSize() == null ? null : sku.getSize().getSizeName(),
                    sku.getImage() == null ? null : SkuImageUrl.of(sku.getUid()),
                    qty(line.getQty()), line.getRate(), line.getGstPercent(),
                    lineAmount, lineGst, lineAmount.add(lineGst),
                    materialsOf(line)));
        }

        List<String> srNos = items.stream()
                .map(ProductionOrderItemResponse::srNo)
                .distinct()
                .toList();
        VendorMaster vendor = po.getVendor();
        return new ProductionOrderResponse(
                po.getId(), po.getUid(), po.getPoNo(), srNos,
                vendor.getSupplierName(), vendor.getUid(), vendor.getCode(),
                po.getPstage().getPstageName(), po.getPstage().getUid(), po.getType().name(),
                po.getPoDate(), po.getDeliveryDate(),
                po.getPurchaseConcern() == null ? null : po.getPurchaseConcern().getUsername(),
                po.getPurchaseConcern() == null ? null : po.getPurchaseConcern().getUid(),
                po.getDeliverTo() == null ? null : po.getDeliverTo().getPlantUnitName(),
                po.getDeliverTo() == null ? null : po.getDeliverTo().getUid(),
                po.getRemarks(), po.isApproved(), items,
                qty(pieces), amount, gstAmount, amount.add(gstAmount),
                po.getCreatedDate().orElse(null), po.getLastModifiedDate().orElse(null));
    }

    private static List<ProductionOrderItemMaterialResponse> materialsOf(ProductionOrderItem line) {
        return line.getMaterials().stream()
                .map(material -> new ProductionOrderItemMaterialResponse(
                        material.getUid(), material.getMaterialName(), material.materialUid(),
                        material.getMaterialType().name(), material.getColour(),
                        material.getSize(), material.getUnitName(), material.getStage(),
                        line.getSku().getItemCode(), qty(material.getQty())))
                .toList();
    }

    // "PPO/2627/000001 / Acme Weavers" - enough to know which order an audit entry belongs to
    private static String describe(ProductionOrder po) {
        String vendor = po.getVendor().getSupplierName() != null
                ? po.getVendor().getSupplierName()
                : po.getVendor().getUid();
        return (po.getPoNo() == null ? po.getUid() : po.getPoNo()) + " / " + vendor;
    }

    private static String describeSku(ProductionPlanSkuResponse sku) {
        StringBuilder text = new StringBuilder(
                sku.itemCode() == null ? sku.skuUid() : sku.itemCode());
        if (sku.itemName() != null) {
            text.append(" (").append(sku.itemName()).append(')');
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
