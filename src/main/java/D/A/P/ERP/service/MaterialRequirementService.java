package D.A.P.ERP.service;

import D.A.P.ERP.entity.Bom;
import D.A.P.ERP.entity.BomAccessory;
import D.A.P.ERP.entity.BomSubItem;
import D.A.P.ERP.entity.BomYarn;
import D.A.P.ERP.entity.OrderedItem;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.SROrder;
import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.payload.response.MaterialLineResponse;
import D.A.P.ERP.payload.response.MaterialRequirementResponse;
import D.A.P.ERP.payload.response.MaterialRequirementSkuResponse;
import D.A.P.ERP.payload.response.MaterialRequirementSrResponse;
import D.A.P.ERP.payload.response.MaterialTotalResponse;
import D.A.P.ERP.repo.BomRepository;
import D.A.P.ERP.repo.SROrderRepository;
import D.A.P.ERP.utils.SkuImageUrl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * What an SR order needs buying and issuing: every material on every SKU's bill of material,
 * multiplied by how many of that SKU were ordered, and then added up across the order.
 * <p>
 * Nothing is stored. This is worked out from the order and the BOMs each time it is asked for,
 * so changing a BOM changes what the order needs without anything having to be recalculated.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MaterialRequirementService extends BaseService {

    private static final int QTY_SCALE = 4;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final SROrderRepository srOrderRepository;
    private final BomRepository bomRepository;

    /**
     * Every SR order, with just enough on each to choose one: the number, the buyer, how many
     * styles it covers and how many pieces in all.
     */
    public List<MaterialRequirementSrResponse> getOrders() {
        List<MaterialRequirementSrResponse> orders = srOrderRepository.findAll().stream()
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

        List<MaterialRequirementSkuResponse> skus = new ArrayList<>(order.getItems().size());
        // one row per material, in the order they were first seen, with the SKUs that need it
        Map<String, Total> totals = new LinkedHashMap<>();

        for (OrderedItem item : order.getItems()) {
            SKUMaster sku = item.getSku();
            Bom bom = chosenBom(bomsBySku.getOrDefault(sku.getUid(), List.of()), item);
            BigDecimal qty = item.getQty() == null ? BigDecimal.ZERO : item.getQty();

            List<MaterialLineResponse> materials = bom == null ? List.of() : lines(bom, qty);
            materials.forEach(line -> addToTotal(totals, line, sku.getItemCode()));

            skus.add(new MaterialRequirementSkuResponse(
                    item.getUid(), sku.getItemCode(), sku.getUid(), sku.getStyleName(),
                    sku.getColour() == null ? null : sku.getColour().getColourName(),
                    sku.getSize() == null ? null : sku.getSize().getSizeName(),
                    sku.getImage() == null ? null : sku.getImage().getImagePath(),
                    sku.getImage() == null ? null : SkuImageUrl.of(sku.getUid()),
                    item.getQty(),
                    item.getBomType() == null ? null : item.getBomType().name(),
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
     * The BOM a line is made to. A line that names a type gets that one; one that does not gets
     * the SKU's most recent, the same BOM a new line would have defaulted to.
     */
    private static Bom chosenBom(List<Bom> boms, OrderedItem item) {
        if (item.getBomType() != null) {
            return boms.stream()
                    .filter(bom -> bom.getType() == item.getBomType())
                    .findFirst()
                    .orElse(null);
        }
        return boms.stream().max(Comparator.comparing(Bom::getId)).orElse(null);
    }

    private static List<MaterialLineResponse> lines(Bom bom, BigDecimal orderQty) {
        List<MaterialLineResponse> lines = new ArrayList<>();
        for (BomYarn line : bom.getYarns()) {
            lines.add(new MaterialLineResponse(
                    line.getYarn().getYarnName(), line.getYarn().getUid(), "YARN",
                    // the colour the BOM asks for, falling back to the one the yarn is filed under
                    line.getColour() != null ? line.getColour().getColourName()
                            : line.getYarn().getColour() == null ? null
                            : line.getYarn().getColour().getColourName(),
                    null,
                    line.getPstage() == null ? null : line.getPstage().getPstageName(),
                    line.isDyeing(), line.getQty(), waste(line.getWaste()),
                    required(line.getQty(), line.getWaste(), orderQty),
                    unitName(line.getUnit(), line.getYarn().getUnit())));
        }
        for (BomSubItem line : bom.getSubItems()) {
            lines.add(new MaterialLineResponse(
                    line.getSubItem().getItemName(), line.getSubItem().getUid(), "SUB_ITEM",
                    line.getSubItem().getColour() == null ? null
                            : line.getSubItem().getColour().getColourName(),
                    line.getSubItem().getSize() == null ? null
                            : line.getSubItem().getSize().getSizeName(),
                    line.getPstage() == null ? null : line.getPstage().getPstageName(),
                    false, line.getQty(), waste(line.getWaste()),
                    required(line.getQty(), line.getWaste(), orderQty),
                    unitName(line.getUnit(), line.getSubItem().getUnit())));
        }
        for (BomAccessory line : bom.getAccessories()) {
            lines.add(new MaterialLineResponse(
                    line.getAccessories().getAccessoriesName(), line.getAccessories().getUid(),
                    "ACCESSORIES",
                    null,
                    line.getAccessories().getSize() == null ? null
                            : line.getAccessories().getSize().getSizeName(),
                    line.getPstage() == null ? null : line.getPstage().getPstageName(),
                    false, line.getQty(), waste(line.getWaste()),
                    required(line.getQty(), line.getWaste(), orderQty),
                    unitName(line.getUnit(), line.getAccessories().getUnit())));
        }
        return lines;
    }

    /**
     * How much of a material the order needs: the amount per piece, times the pieces, plus the
     * waste that is expected on top.
     */
    private static BigDecimal required(BigDecimal unitQty, BigDecimal waste, BigDecimal orderQty) {
        if (unitQty == null || orderQty == null) {
            return BigDecimal.ZERO.setScale(QTY_SCALE, RoundingMode.HALF_UP);
        }
        BigDecimal factor = BigDecimal.ONE.add(waste(waste).divide(HUNDRED, 6, RoundingMode.HALF_UP));
        return unitQty.multiply(orderQty).multiply(factor).setScale(QTY_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal waste(BigDecimal waste) {
        return waste == null ? BigDecimal.ZERO : waste;
    }

    /**
     * The unit the BOM line names, or the one the material is normally measured in.
     */
    private static String unitName(UnitMaster lineUnit, UnitMaster materialUnit) {
        UnitMaster unit = lineUnit != null ? lineUnit : materialUnit;
        return unit == null ? null : unit.getUnitName();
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
                    qty.setScale(QTY_SCALE, RoundingMode.HALF_UP), first.unit());
        }
    }
}
