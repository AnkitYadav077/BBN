package D.A.P.ERP.service;

import D.A.P.ERP.entity.Bom;
import D.A.P.ERP.entity.OrderedItem;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.SROrder;
import D.A.P.ERP.entity.SubItemBom;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.payload.response.MaterialLineResponse;
import D.A.P.ERP.payload.response.MaterialRequirementResponse;
import D.A.P.ERP.payload.response.MaterialRequirementSkuResponse;
import D.A.P.ERP.payload.response.MaterialRequirementSrResponse;
import D.A.P.ERP.payload.response.MaterialTotalResponse;
import D.A.P.ERP.repo.BomRepository;
import D.A.P.ERP.repo.SROrderRepository;
import D.A.P.ERP.repo.SubItemBomRepository;
import D.A.P.ERP.utils.MaterialLines;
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

    /**
     * Every <strong>approved</strong> SR order, with just enough on each to choose one: the
     * number, the buyer, how many styles it covers and how many pieces in all. An order still
     * waiting for approval is not being made yet, so nothing needs buying for it.
     */
    public List<MaterialRequirementSrResponse> getOrders() {
        // only orders an admin has approved; a pending one is not being made yet
        List<MaterialRequirementSrResponse> orders = srOrderRepository.findByApproved(true).stream()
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

        // every BOM of every SKU on the order, in one query rather than one per line
        List<String> skuUids = order.getItems().stream()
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

        List<MaterialRequirementSkuResponse> skus = new ArrayList<>(order.getItems().size());
        // one row per material, in the order they were first seen, with the SKUs that need it
        Map<String, Total> totals = new LinkedHashMap<>();

        for (OrderedItem item : order.getItems()) {
            SKUMaster sku = item.getSku();
            Bom bom = chosenBom(bomsBySku.getOrDefault(sku.getUid(), List.of()), item,
                    order.isApproved());
            BigDecimal qty = item.getQty() == null ? BigDecimal.ZERO : item.getQty();

            List<MaterialLineResponse> materials = MaterialLines.of(bom, qty, subItemBoms);
            materials.forEach(line -> addToTotal(totals, line, sku.getItemCode()));

            skus.add(new MaterialRequirementSkuResponse(
                    item.getUid(), sku.getItemCode(), sku.getUid(), sku.getStyleName(),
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
                order.getBuyer().getBuyerName(), styles(order), orderQty(order), skus, combined);
    }

    // ------------------------------------------------------------------ working it out

    /**
     * The BOM a line is made to. A line that names a type gets that one. One that does not gets
     * the SKU's most recent, but only on an approved order - a pending one has nothing chosen for
     * it, because what it is to be made to is not settled until an admin approves it.
     */
    private static Bom chosenBom(List<Bom> boms, OrderedItem item, boolean approved) {
        if (item.getBomType() != null) {
            return boms.stream()
                    .filter(bom -> bom.getType() == item.getBomType())
                    .findFirst()
                    .orElse(null);
        }
        // a pending order is not being made to anything yet, so nothing is guessed for it
        if (!approved) {
            return null;
        }
        return boms.stream().max(Comparator.comparing(Bom::getId)).orElse(null);
    }

    private static int styles(SROrder order) {
        return (int) order.getItems().stream().map(item -> item.getSku().getUid()).distinct().count();
    }

    private static BigDecimal orderQty(SROrder order) {
        return order.getItems().stream()
                .map(OrderedItem::getQty)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Adds a SKU's need for a material to the order's total. The same material in two colours is
     * two totals, because they are bought apart; the same material in one colour on two SKUs is
     * one total naming both.
     */
    private static void addToTotal(Map<String, Total> totals, MaterialLineResponse line, String sku) {
        String key = String.join("|", line.materialType(), line.materialUid(),
                String.valueOf(line.colour()), String.valueOf(line.unit()));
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
