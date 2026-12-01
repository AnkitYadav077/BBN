package D.A.P.ERP.service;

import D.A.P.ERP.entity.GoodsOutward;
import D.A.P.ERP.entity.GoodsOutwardItem;
import D.A.P.ERP.entity.ItemMaster;
import D.A.P.ERP.entity.RentOrder;
import D.A.P.ERP.entity.RentOrderItem;
import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.payload.request.GoodsOutwardCreateRequest;
import D.A.P.ERP.payload.request.GoodsOutwardLineRequest;
import D.A.P.ERP.payload.response.GoodsOutwardResponse;
import D.A.P.ERP.payload.response.OutwardOrderResponse;
import D.A.P.ERP.payload.response.OutwardPendingOrderResponse;
import D.A.P.ERP.repo.GoodsOutwardRepository;
import D.A.P.ERP.repo.RentOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Goods outward: sending goods out against an approved rent order on a delivery challan. What is
 * sent moves from reserved to in use on the stock, and in stock goes down by the same amount.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GoodsOutwardService extends BaseService {

    private static final String RESOURCE = "Goods outward";

    private final GoodsOutwardRepository goodsOutwardRepository;
    private final RentOrderRepository rentOrderRepository;
    private final RentOrderService rentOrderService;
    private final StockService stockService;
    private final AuditService auditService;
    private final BillService billService;

    /**
     * Just id, uid and number of every approved order with something left to send - for the
     * challan's order dropdown.
     */
    public List<OutwardPendingOrderResponse> pendingOrders() {
        List<OutwardPendingOrderResponse> orders = rentOrderRepository.findIdsWithSomethingToSend().stream()
                .map(row -> new OutwardPendingOrderResponse((Long) row[0], (String) row[1], RentOrder.orderNo((Long) row[0])))
                .toList();
        log.info("Orders with something to send fetched: count={}", orders.size());

        return orders;
    }

    /**
     * An order's lines with what was ordered, what went out on earlier challans and what is still
     * to go. By the order's uid or its number, e.g. "SR-1".
     */
    public OutwardOrderResponse order(String orderRef) {
        RentOrder order = rentOrderService.findByRef(orderRef);
        Map<Long, BigDecimal> sent = rentOrderService.sentPerLine(order.getItems());

        List<OutwardOrderResponse.Line> lines = order.getItems().stream().map(line -> {
            BigDecimal out = sent.getOrDefault(line.getId(), BigDecimal.ZERO);
            ItemMaster item = line.getItem();
            return new OutwardOrderResponse.Line(line.getUid(), item.getItemName(), item.getUid(),
                    item.getSize() == null ? null : item.getSize().getSizeName(),
                    item.getSize() == null ? null : item.getSize().getUid(),
                    line.getQty(), out, line.getQty().subtract(out));
        }).toList();
        BigDecimal remaining = lines.stream().map(OutwardOrderResponse.Line::remaining)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new OutwardOrderResponse(order.getOrderNo(), order.getUid(), order.getCustomer().getCustomerName(),
                order.getCustomer().getUid(), order.getOrderDate(), remaining, lines);
    }

    /**
     * Makes one challan. Every line sent must belong to the order and cannot send more than it has
     * remaining; lines sent as 0 are skipped. The challan number is given here.
     */
    @Transactional
    public GoodsOutwardResponse create(GoodsOutwardCreateRequest request) {
        RentOrder order = rentOrderService.findByRef(request.orderRef());
        // one challan per order at a time, so two can never both send the last of a line
        rentOrderRepository.lockById(order.getId());
        // a billed period is closed: a challan dated in it would make that bill wrong
        billService.requireNotBilled(order, request.challanDate(), "challanDate");
        if (request.challanDate().isBefore(order.getOrderDate())) {
            throw new BadRequestException("challanDate " + request.challanDate() + " is before the order date "
                    + order.getOrderDate() + " of " + order.getOrderNo());
        }

        Map<String, RentOrderItem> lines = order.getItems().stream()
                .collect(Collectors.toMap(RentOrderItem::getUid, Function.identity()));
        Map<Long, BigDecimal> sent = rentOrderService.sentPerLine(order.getItems());

        GoodsOutward challan = new GoodsOutward();
        challan.setRentOrder(order);
        challan.setChallanDate(request.challanDate());
        challan.setVehicleNo(vehicleNo(request.vehicleNo()));
        challan.setRemarks(request.remarks() == null || request.remarks().isBlank() ? null : request.remarks().trim());

        Set<String> seen = new HashSet<>();
        List<String> problems = new ArrayList<>();
        for (GoodsOutwardLineRequest asked : request.items()) {
            if (!seen.add(asked.lineUid())) {
                throw new BadRequestException("Line " + asked.lineUid() + " is sent twice");
            }
            RentOrderItem line = lines.get(asked.lineUid());
            if (line == null) {
                throw new ResourceNotFoundException("Line of " + order.getOrderNo(), "uid", asked.lineUid());
            }
            if (asked.qty().signum() == 0) {
                continue;
            }
            BigDecimal remaining = line.getQty().subtract(sent.getOrDefault(line.getId(), BigDecimal.ZERO));
            if (asked.qty().compareTo(remaining) > 0) {
                problems.add(line.getItem().getItemName() + ": sending " + asked.qty() + " but only "
                        + remaining + " is remaining");
                continue;
            }
            GoodsOutwardItem out = new GoodsOutwardItem();
            out.setRentOrderItem(line);
            out.setItem(line.getItem());
            out.setQty(asked.qty());
            challan.addItem(out);
        }
        if (!problems.isEmpty()) {
            throw new BadRequestException("Cannot send more than is remaining: " + String.join("; ", problems));
        }
        if (challan.getItems().isEmpty()) {
            throw new BadRequestException("Nothing to send: give a quantity above 0 on at least one line");
        }

        // IDENTITY gives the id on insert; the challan number is made from it, so it is unique
        GoodsOutward saved = goodsOutwardRepository.save(challan);
        saved.setChallanNo(GoodsOutward.CHALLAN_PREFIX + saved.getId());
        goodsOutwardRepository.flush();

        // reserved goes down and in use goes up by what was sent
        Set<ItemMaster> items = new HashSet<>();
        saved.getItems().forEach(line -> items.add(line.getItem()));
        stockService.recalculate(items, true);

        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getChallanNo());
        log.info("Goods outward made: challanNo={}, orderNo={}, lines={}, totalQty={}", saved.getChallanNo(),
                order.getOrderNo(), saved.getItems().size(), saved.getTotalQty());

        return toResponse(saved);
    }

    /**
     * Every challan, newest first; only one order's when {@code orderRef} is given.
     */
    public List<GoodsOutwardResponse> getAll(String orderRef) {
        List<GoodsOutward> challans = orderRef == null || orderRef.isBlank()
                ? goodsOutwardRepository.findAllByOrderByIdDesc()
                : goodsOutwardRepository.findByRentOrderOrderByIdDesc(rentOrderService.findByRef(orderRef));
        log.info("Challans fetched: orderRef={}, count={}", orderRef, challans.size());

        return challans.stream().map(GoodsOutwardService::toResponse).toList();
    }

    /**
     * One challan, by its uid or its number, e.g. "OUT-1".
     */
    public GoodsOutwardResponse get(String ref) {
        GoodsOutward challan = ref.toUpperCase(Locale.ROOT).startsWith(GoodsOutward.CHALLAN_PREFIX)
                ? goodsOutwardRepository.findByChallanNoIgnoreCase(ref)
                        .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "challanNo", ref))
                : goodsOutwardRepository.findByUid(ref)
                        .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", ref));
        return toResponse(challan);
    }

    // "gj 01  ab 1234" -> "GJ 01 AB 1234"
    private static String vehicleNo(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
    }

    private static GoodsOutwardResponse toResponse(GoodsOutward g) {
        RentOrder order = g.getRentOrder();
        List<GoodsOutwardResponse.Line> lines = g.getItems().stream().map(line -> new GoodsOutwardResponse.Line(
                line.getUid(), line.getRentOrderItem().getUid(), line.getItem().getItemName(), line.getItem().getUid(),
                line.getItem().getSize() == null ? null : line.getItem().getSize().getSizeName(),
                line.getQty())).toList();
        return new GoodsOutwardResponse(g.getChallanNo(), g.getUid(), order.getOrderNo(), order.getUid(),
                order.getCustomer().getCustomerName(), order.getCustomer().getUid(), g.getChallanDate(),
                g.getVehicleNo(), g.getRemarks(), g.getTotalQty(), lines,
                g.getCreatedBy().map(UserMaster::getUsername).orElse(null), g.getCreatedDate().orElse(null));
    }
}
