package D.A.P.ERP.service;

import D.A.P.ERP.entity.Bom;
import D.A.P.ERP.entity.SROrderApprovedItem;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.SROrder;
import D.A.P.ERP.entity.PurchaseOrderItem;
import D.A.P.ERP.entity.SubItemBom;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.payload.response.MaterialLineResponse;
import D.A.P.ERP.payload.response.MaterialRequirementResponse;
import D.A.P.ERP.payload.response.MaterialRequirementSkuResponse;
import D.A.P.ERP.payload.response.MaterialRequirementSrResponse;
import D.A.P.ERP.payload.response.MaterialStatusResponse;
import D.A.P.ERP.payload.response.MaterialTotalResponse;
import D.A.P.ERP.repo.BomRepository;
import D.A.P.ERP.repo.PurchaseOrderRepository;
import D.A.P.ERP.repo.SROrderRepository;
import D.A.P.ERP.repo.SubItemBomRepository;
import D.A.P.ERP.utils.MaterialLines;
import D.A.P.ERP.utils.RequirementKey;
import D.A.P.ERP.utils.SkuImageUrl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * What an SR order needs buying and issuing: every material on every SKU's bill of material,
 * multiplied by how many of that SKU were ordered, and then added up across the order.
 * <p>
 * Nothing is stored here: this is worked out each time it is asked for. What it reads, though,
 * is the copy of a BOM taken when it was last <strong>approved</strong>, not the live lines, so
 * editing a BOM cannot move the numbers under a placed order - the new ones appear only once an
 * admin has approved the edit.
 * <p>
 * Only approved orders are listed, for the same reason: one still waiting for approval is not
 * being made yet, so nothing needs buying for it.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MaterialRequirementService extends BaseService {

    private final SROrderRepository srOrderRepository;
    private final BomRepository bomRepository;
    private final SubItemBomRepository subItemBomRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;

    /**
     * Every <strong>approved</strong> SR order, with just enough on each to choose one: the
     * number, the buyer, how many styles it covers and how many pieces in all. An order still
     * waiting for approval is not being made yet, so nothing needs buying for it.
     */
    public List<MaterialRequirementSrResponse> getOrders() {
        // every order that has ever been approved. One edited since is listed with the figures
        // that were last signed off, not the edited ones; one never approved is not listed at all.
        List<MaterialRequirementSrResponse> orders = srOrderRepository.findByEverApproved(true).stream()
                .map(order -> new MaterialRequirementSrResponse(
                        order.getUid(),
                        SROrder.ION_PREFIX + order.getIon(),
                        order.getOrderDate(),
                        order.getBuyerOrderNo(),
                        order.getBuyer().getBuyerCode(),
                        order.getBuyer().getBuyerName(),
                        styles(order),
                        orderQty(order)))
                .toList();
        log.info("Material requirement orders fetched: count={}", orders.size());

        return orders;
    }

    /**
     * One order's requirements: each SKU with its materials, then the same materials added up
     * across the order.
     */
    public MaterialRequirementResponse getByOrderUid(String orderUid) {
        SROrder order = srOrderRepository.findByUid(orderUid)
                .orElseThrow(() -> new ResourceNotFoundException("SR order", "uid", orderUid));

        // the lines as they were last approved, which is what the figures are worked out from.
        // An order never approved has none, and comes back with no SKUs at all.
        List<SROrderApprovedItem> approvedItems = order.getApprovedItems();

        // every BOM of every SKU on the order, in one query rather than one per line
        List<String> skuUids = approvedItems.stream()
                .map(item -> item.getSku().getUid())
                .distinct()
                .toList();
        Map<String, List<Bom>> bomsBySku = new LinkedHashMap<>();
        if (!skuUids.isEmpty()) {
            for (Bom bom : bomRepository.findBySkuUidIn(skuUids)) {
                bomsBySku.computeIfAbsent(bom.getSku().getUid(), k -> new ArrayList<>()).add(bom);
            }
        }

        // a sub item on a BOM may be made here rather than bought in, and then it has a BOM of
        // its own to open. One lookup, remembered as it goes, serves every line: the same sub item
        // on two SKUs is fetched once.
        Map<String, Optional<SubItemBom>> subItemBomCache = new HashMap<>();
        Function<String, SubItemBom> subItemBoms = subItemUid -> subItemBomCache
                .computeIfAbsent(subItemUid, subItemBomRepository::findBySubItemUid)
                .orElse(null);

        List<MaterialRequirementSkuResponse> skus = new ArrayList<>(approvedItems.size());
        // one row per material, in the order they were first seen, with the SKUs that need it
        Map<String, Total> totals = new LinkedHashMap<>();

        for (SROrderApprovedItem item : approvedItems) {
            SKUMaster sku = item.getSku();
            Bom bom = chosenBom(bomsBySku.getOrDefault(sku.getUid(), List.of()), item);
            BigDecimal qty = item.getQty() == null ? BigDecimal.ZERO : item.getQty();

            List<MaterialLineResponse> materials = MaterialLines.of(bom, qty, subItemBoms);
            materials.forEach(line -> addToTotal(totals, line, sku.getItemCode()));

            skus.add(new MaterialRequirementSkuResponse(
                    item.getItemUid(), sku.getItemCode(), sku.getUid(), sku.getStyleName(),
                    sku.getColour() == null ? null : sku.getColour().getColourName(),
                    sku.getSize() == null ? null : sku.getSize().getSizeName(),
                    sku.getImage() == null ? null : sku.getImage().getImagePath(),
                    sku.getImage() == null ? null : SkuImageUrl.of(sku.getUid()),
                    item.getQty(),
                    item.getBomType() == null ? null : item.getBomType().name(),
                    bom != null && bom.isStatus(),
                    materials));
        }

        List<MaterialTotalResponse> combined = totals.values().stream()
                .map(Total::toResponse)
                .toList();
        log.info("Material requirements fetched: orderUid={}, skus={}, materials={}", orderUid,
                skus.size(), combined.size());

        return new MaterialRequirementResponse(
                order.getUid(), SROrder.ION_PREFIX + order.getIon(), order.getOrderDate(),
                order.getBuyerOrderNo(), order.getBuyer().getBuyerCode(),
                order.getBuyer().getBuyerName(), styles(order), orderQty(order), skus, combined,
                materialStatus(orderUid, combined));
    }

    /**
     * Each material beside the purchase orders cut for it.
     * <p>
     * One row per purchase order and per way it was bought, so a material bought from four
     * vendors appears four times,
     * each row naming its own order and what was bought on it. A material nothing has been
     * ordered for yet gets a single row with no order on it, which is what makes this a status
     * of everything rather than only of what has been started.
     * <p>
     * An order counts whether or not it has been approved, the same way the purchase screen
     * counts it: a quantity promised to a vendor is not available to promise again. Each row
     * carries {@code poApproved} so a screen can still tell the two apart.
     */
    private List<MaterialStatusResponse> materialStatus(String orderUid,
                                                        List<MaterialTotalResponse> totals) {
        // the lines already ordered, gathered per requirement and then per purchase order
        Map<String, Map<String, OrderedOnPo>> byRequirement = new LinkedHashMap<>();
        for (PurchaseOrderItem line : purchaseOrderRepository.findLinesBySrOrder(orderUid)) {
            byRequirement
                    .computeIfAbsent(RequirementKey.of(line), k -> new LinkedHashMap<>())
                    // per order and per way it was bought: one order that job worked some of a
                    // sub item and bought the rest did two things, not one
                    .computeIfAbsent(line.getPurchaseOrder().getUid()
                                    + "|" + (line.getSubItemType() == null ? "" : line.getSubItemType()),
                            k -> new OrderedOnPo(line))
                    .add(line.getQty());
        }

        List<MaterialStatusResponse> status = new ArrayList<>();
        for (MaterialTotalResponse total : totals) {
            String key = RequirementKey.of(total.materialType(), total.materialUid(),
                    total.colour(), total.unit());
            Map<String, OrderedOnPo> onPos = byRequirement.getOrDefault(key, Map.of());

            BigDecimal orderedInAll = onPos.values().stream()
                    .map(OrderedOnPo::qty)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            // what is left of the material as a whole, so it reads the same on each of its rows
            BigDecimal balance = MaterialLines.scale(
                    total.totalReqdQty().subtract(orderedInAll).max(BigDecimal.ZERO));

            if (onPos.isEmpty()) {
                status.add(new MaterialStatusResponse(total.material(), total.materialUid(),
                        total.materialType(), total.colour(), total.unit(),
                        total.totalReqdQty(), null, null, null, null, null, null, false,
                        MaterialLines.scale(BigDecimal.ZERO), balance));
                continue;
            }
            for (OrderedOnPo onPo : onPos.values()) {
                status.add(new MaterialStatusResponse(total.material(), total.materialUid(),
                        total.materialType(), total.colour(), total.unit(),
                        total.totalReqdQty(), onPo.poNo(), onPo.vendor(), onPo.vendorUid(),
                        onPo.subItemType(), onPo.poDate(), onPo.poCreatedDate(), onPo.approved(),
                        MaterialLines.scale(onPo.qty()), balance));
            }
        }
        log.info("Material status built: orderUid={}, rows={}", orderUid, status.size());

        return status;
    }

    /**
     * How much of one material one purchase order bought. A purchase order can carry the same
     * material on two lines, so they are added up rather than shown twice.
     */
    private static final class OrderedOnPo {
        private final String poNo;
        private final String vendor;
        private final String vendorUid;
        private final String subItemType;
        private final java.time.LocalDate poDate;
        private final java.time.LocalDateTime poCreatedDate;
        private final boolean approved;
        private BigDecimal qty = BigDecimal.ZERO;

        private OrderedOnPo(PurchaseOrderItem line) {
            this.poNo = line.getPurchaseOrder().getPoNo();
            this.vendor = line.getPurchaseOrder().getVendor().getSupplierName();
            this.vendorUid = line.getPurchaseOrder().getVendor().getUid();
            this.subItemType = line.getSubItemType() == null ? null : line.getSubItemType().name();
            this.poDate = line.getPurchaseOrder().getPoDate();
            this.poCreatedDate = line.getPurchaseOrder().getCreatedDate().orElse(null);
            this.approved = line.getPurchaseOrder().isApproved();
        }

        private void add(BigDecimal more) {
            qty = qty.add(more == null ? BigDecimal.ZERO : more);
        }

        private String poNo() {
            return poNo;
        }

        private String vendor() {
            return vendor;
        }

        private String vendorUid() {
            return vendorUid;
        }

        private String subItemType() {
            return subItemType;
        }

        private java.time.LocalDate poDate() {
            return poDate;
        }

        private java.time.LocalDateTime poCreatedDate() {
            return poCreatedDate;
        }

        private boolean approved() {
            return approved;
        }

        private BigDecimal qty() {
            return qty;
        }
    }

    // ------------------------------------------------------------------ working it out

    /**
     * The BOM an approved line is made to - the type that was approved with it.
     * <p>
     * A line approved without one is a SKU that had no BOM at the time. Nothing was signed off
     * for it, so there is nothing an edit could move, and the SKU's most recent BOM is used if
     * one has been made since. That is also what stops such a line being stuck with nothing for
     * ever, since approving an already approved order does not take a fresh copy.
     */
    private static Bom chosenBom(List<Bom> boms, SROrderApprovedItem item) {
        if (item.getBomType() != null) {
            return boms.stream()
                    .filter(bom -> bom.getType() == item.getBomType())
                    .findFirst()
                    .orElse(null);
        }
        return boms.stream().max(Comparator.comparing(Bom::getId)).orElse(null);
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

    /**
     * Adds a SKU's need for a material to the order's total. The same material in two colours is
     * two totals, because they are bought apart; the same material in one colour on two SKUs is
     * one total naming both.
     */
    private static void addToTotal(Map<String, Total> totals, MaterialLineResponse line, String sku) {
        String key = RequirementKey.of(line.materialType(), line.materialUid(), line.colour(),
                line.unit());
        totals.computeIfAbsent(key, k -> new Total(line)).add(line.reqdQty(), sku);
    }

    /**
     * One material being added up as the order's SKUs are walked.
     */
    private static final class Total {
        private final MaterialLineResponse first;
        private final LinkedHashSet<String> usedIn = new LinkedHashSet<>();
        private BigDecimal qty = BigDecimal.ZERO;

        private Total(MaterialLineResponse first) {
            this.first = first;
        }

        private void add(BigDecimal reqdQty, String sku) {
            qty = qty.add(reqdQty);
            usedIn.add(sku);
        }

        private MaterialTotalResponse toResponse() {
            return new MaterialTotalResponse(first.material(), first.materialUid(),
                    first.materialType(), first.colour(), first.size(), List.copyOf(usedIn),
                    MaterialLines.scale(qty), first.unit());
        }
    }
}
