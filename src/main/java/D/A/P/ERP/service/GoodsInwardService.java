package D.A.P.ERP.service;

import D.A.P.ERP.entity.GoodsInward;
import D.A.P.ERP.entity.GoodsInwardItem;
import D.A.P.ERP.entity.ItemMaster;
import D.A.P.ERP.entity.RentOrder;
import D.A.P.ERP.entity.RentOrderItem;
import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.payload.request.GoodsInwardCreateRequest;
import D.A.P.ERP.payload.request.GoodsInwardLineRequest;
import D.A.P.ERP.payload.response.GoodsInwardResponse;
import D.A.P.ERP.payload.response.InwardOrderResponse;
import D.A.P.ERP.payload.response.InwardPendingOrderResponse;
import D.A.P.ERP.repo.GoodsInwardRepository;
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
 * Goods inward: goods coming back from the customer against a rent order, on a return challan.
 * What comes back leaves in use, so in stock and available go back up by the same amount.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GoodsInwardService extends BaseService {

    private static final String RESOURCE = "Goods inward";

    private final GoodsInwardRepository goodsInwardRepository;
    private final RentOrderRepository rentOrderRepository;
    private final RentOrderService rentOrderService;
    private final StockService stockService;
    private final AuditService auditService;
    private final BillService billService;

    /**
     * Just id, uid and number of every order with material still out with the customer - for the
     * return challan's order dropdown.
     */
    public List<InwardPendingOrderResponse> pendingOrders() {
        List<InwardPendingOrderResponse> orders = rentOrderRepository.findIdsWithMaterialOut().stream()
                .map(row -> new InwardPendingOrderResponse((Long) row[0], (String) row[1], RentOrder.orderNo((Long) row[0])))
                .toList();
        log.info("Orders with material out fetched: count={}", orders.size());

        return orders;
    }

    /**
     * An order's lines that have gone out: total out, returned earlier, still with the customer.
     * By the order's uid or its number, e.g. "SR-1".
     */
    public InwardOrderResponse order(String orderRef) {
        RentOrder order = rentOrderService.findByRef(orderRef);
        Map<Long, BigDecimal> sent = rentOrderService.sentPerLine(order.getItems());
        Map<Long, BigDecimal> returned = rentOrderService.returnedPerLine(order.getItems());

        List<InwardOrderResponse.Line> lines = order.getItems().stream()
                // only what has gone out can come back
                .filter(line -> sent.containsKey(line.getId()))
                .map(line -> {
                    BigDecimal out = sent.get(line.getId());
                    BigDecimal back = returned.getOrDefault(line.getId(), BigDecimal.ZERO);
                    ItemMaster item = line.getItem();
                    return new InwardOrderResponse.Line(line.getUid(), item.getItemName(), item.getUid(),
                            item.getSize() == null ? null : item.getSize().getSizeName(),
                            item.getSize() == null ? null : item.getSize().getUid(),
                            out, back, out.subtract(back));
                }).toList();

        return new InwardOrderResponse(order.getOrderNo(), order.getUid(), order.getCustomer().getCustomerName(),
                order.getCustomer().getUid(), order.getOrderDate(),
                sum(lines, InwardOrderResponse.Line::totalOut), sum(lines, InwardOrderResponse.Line::returnedEarlier),
                sum(lines, InwardOrderResponse.Line::withCustomer), lines);
    }

    /**
     * Makes one return challan. Every line must belong to the order and cannot bring back more than
     * is still with the customer; lines sent as 0 are skipped. The challan number is given here.
     */
    @Transactional
    public GoodsInwardResponse create(GoodsInwardCreateRequest request) {
        RentOrder order = rentOrderService.findByRef(request.orderRef());
        // one challan per order at a time, so two can never both bring back the same goods
        rentOrderRepository.lockById(order.getId());
        // a billed period is closed: a challan dated in it would make that bill wrong
        billService.requireNotBilled(order, request.returnDate(), "returnDate");
        if (request.returnDate().isBefore(order.getOrderDate())) {
            throw new BadRequestException("returnDate " + request.returnDate() + " is before the order date "
                    + order.getOrderDate() + " of " + order.getOrderNo());
        }

        Map<String, RentOrderItem> lines = order.getItems().stream()
                .collect(Collectors.toMap(RentOrderItem::getUid, Function.identity()));
        Map<Long, BigDecimal> sent = rentOrderService.sentPerLine(order.getItems());
        Map<Long, BigDecimal> returned = rentOrderService.returnedPerLine(order.getItems());

        GoodsInward challan = new GoodsInward();
        challan.setRentOrder(order);
        challan.setReturnDate(request.returnDate());
        challan.setVehicleNo(vehicleNo(request.vehicleNo()));
        challan.setRemarks(request.remarks() == null || request.remarks().isBlank() ? null : request.remarks().trim());

        Set<String> seen = new HashSet<>();
        List<String> problems = new ArrayList<>();
        for (GoodsInwardLineRequest asked : request.items()) {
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
            BigDecimal withCustomer = sent.getOrDefault(line.getId(), BigDecimal.ZERO)
                    .subtract(returned.getOrDefault(line.getId(), BigDecimal.ZERO));
            if (asked.qty().compareTo(withCustomer) > 0) {
                problems.add(line.getItem().getItemName() + ": returning " + asked.qty() + " but only "
                        + withCustomer + " is with the customer");
                continue;
            }
            GoodsInwardItem back = new GoodsInwardItem();
            back.setRentOrderItem(line);
            back.setItem(line.getItem());
            back.setQty(asked.qty());
            challan.addItem(back);
        }
        if (!problems.isEmpty()) {
            throw new BadRequestException("Cannot return more than is with the customer: " + String.join("; ", problems));
        }
        if (challan.getItems().isEmpty()) {
            throw new BadRequestException("Nothing to return: give a quantity above 0 on at least one line");
        }

        // IDENTITY gives the id on insert; the challan number is made from it, so it is unique
        GoodsInward saved = goodsInwardRepository.save(challan);
        saved.setChallanNo(GoodsInward.CHALLAN_PREFIX + saved.getId());
        goodsInwardRepository.flush();

        // in use goes down, in stock and available up, by what came back
        Set<ItemMaster> items = new HashSet<>();
        saved.getItems().forEach(line -> items.add(line.getItem()));
        stockService.recalculate(items, false);

        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getChallanNo());
        log.info("Goods inward made: challanNo={}, orderNo={}, lines={}, totalQty={}", saved.getChallanNo(),
                order.getOrderNo(), saved.getItems().size(), saved.getTotalQty());

        return toResponse(saved);
    }

    /**
     * Every return challan, newest first; only one order's when {@code orderRef} is given.
     */
    public List<GoodsInwardResponse> getAll(String orderRef) {
        List<GoodsInward> challans = orderRef == null || orderRef.isBlank()
                ? goodsInwardRepository.findAllByOrderByIdDesc()
                : goodsInwardRepository.findByRentOrderOrderByIdDesc(rentOrderService.findByRef(orderRef));
        log.info("Return challans fetched: orderRef={}, count={}", orderRef, challans.size());

        return challans.stream().map(GoodsInwardService::toResponse).toList();
    }

    /**
     * One return challan, by its uid or its number, e.g. "RC-1".
     */
    public GoodsInwardResponse get(String ref) {
        GoodsInward challan = ref.toUpperCase(Locale.ROOT).startsWith(GoodsInward.CHALLAN_PREFIX)
                ? goodsInwardRepository.findByChallanNoIgnoreCase(ref)
                        .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "challanNo", ref))
                : goodsInwardRepository.findByUid(ref)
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

    private static BigDecimal sum(List<InwardOrderResponse.Line> lines, Function<InwardOrderResponse.Line, BigDecimal> f) {
        return lines.stream().map(f).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static GoodsInwardResponse toResponse(GoodsInward g) {
        RentOrder order = g.getRentOrder();
        List<GoodsInwardResponse.Line> lines = g.getItems().stream().map(line -> new GoodsInwardResponse.Line(
                line.getUid(), line.getRentOrderItem().getUid(), line.getItem().getItemName(), line.getItem().getUid(),
                line.getItem().getSize() == null ? null : line.getItem().getSize().getSizeName(),
                line.getQty())).toList();
        return new GoodsInwardResponse(g.getChallanNo(), g.getUid(), order.getOrderNo(), order.getUid(),
                order.getCustomer().getCustomerName(), order.getCustomer().getUid(), g.getReturnDate(),
                g.getVehicleNo(), g.getRemarks(), g.getTotalQty(), lines,
                g.getCreatedBy().map(UserMaster::getUsername).orElse(null), g.getCreatedDate().orElse(null));
    }
}
