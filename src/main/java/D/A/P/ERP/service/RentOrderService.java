package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.ItemMaster;
import D.A.P.ERP.entity.RentOrder;
import D.A.P.ERP.entity.RentOrderItem;
import D.A.P.ERP.entity.RentOrderRequest;
import D.A.P.ERP.entity.RentOrderRequestItem;
import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.enums.RequestStatus;
import D.A.P.ERP.enums.RequestType;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.RentOrderMapper;
import D.A.P.ERP.payload.response.RentOrderResponse;
import D.A.P.ERP.repo.GoodsInwardItemRepository;
import D.A.P.ERP.repo.GoodsOutwardItemRepository;
import D.A.P.ERP.repo.GoodsOutwardRepository;
import D.A.P.ERP.repo.RentOrderRepository;
import D.A.P.ERP.repo.RentOrderRequestItemRepository;
import D.A.P.ERP.repo.RentOrderRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Approved rent orders. They are read here and deleted here, but never written directly: every
 * create and every change arrives through {@link RentOrderRequestService} and lands here only
 * through {@link #apply}, which runs when a request is approved.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RentOrderService extends BaseService {

    static final String RESOURCE = "Rent order";

    private final RentOrderRepository rentOrderRepository;
    private final RentOrderRequestRepository requestRepository;
    private final RentOrderRequestItemRepository requestItemRepository;
    private final StockService stockService;
    private final GoodsOutwardRepository goodsOutwardRepository;
    private final GoodsOutwardItemRepository goodsOutwardItemRepository;
    private final GoodsInwardItemRepository goodsInwardItemRepository;
    private final RentOrderMapper rentOrderMapper;
    private final AuditService auditService;

    /**
     * One order, by its uid or by its order number, e.g. "SR-1".
     */
    public RentOrderResponse get(String ref) {
        RentOrder order = findByRef(ref);
        log.info("Rent order fetched: orderNo={}", order.getOrderNo());

        return rentOrderMapper.toResponse(order);
    }

    public List<RentOrderResponse> getAll() {
        List<RentOrder> orders = rentOrderRepository.findAll();
        log.info("All rent orders fetched: count={}", orders.size());

        return rentOrderMapper.toResponseList(orders);
    }

    /**
     * Deletes an approved order and its lines. Its requests stay as history but stop pointing at
     * it. Refused while a change to it is waiting for approval: that has to be decided first.
     */
    @Transactional
    public void delete(String ref) {
        RentOrder order = findByRef(ref);
        if (requestRepository.existsByRentOrderAndStatus(order, RequestStatus.PENDING)) {
            throw new BadRequestException("Cannot delete " + order.getOrderNo()
                    + " because a change to it is waiting for approval; approve, reject or cancel it first");
        }
        if (goodsOutwardRepository.existsByRentOrder(order)) {
            throw new BadRequestException("Cannot delete " + order.getOrderNo()
                    + " because goods have already been sent out against it");
        }

        Set<ItemMaster> freed = new HashSet<>();
        order.getItems().forEach(line -> freed.add(line.getItem()));

        requestItemRepository.detachFrom(order);
        requestRepository.detachFrom(order);
        auditService.recordDelete(RESOURCE, order.getUid(), order.getOrderNo());
        rentOrderRepository.delete(order);
        rentOrderRepository.flush();
        // what the order reserved is free again
        stockService.recalculate(freed, false);
        log.info("Rent order deleted: orderNo={}, uid={}", order.getOrderNo(), order.getUid());
    }

    /**
     * Writes an approved request into rent_order and rent_order_item. A CREATE makes the order; an
     * UPDATE rewrites the order to match the request exactly - header, every line it keeps (in
     * place, so their uids survive), the lines it adds - and removes the lines it left out.
     */
    @Transactional
    public RentOrder apply(RentOrderRequest request, UserMaster approver) {
        boolean creating = request.getRequestType() == RequestType.CREATE;
        RentOrder order = creating ? new RentOrder() : request.getRentOrder();
        if (!creating) {
            // the same lock a challan takes, so no challan can send goods between this check and
            // the change being written
            rentOrderRepository.lockById(order.getId());
            // goods may have gone out since the change was asked for
            requireConsistentWithDispatch(order, request);
        }
        String before = creating ? null : summary(order);

        order.copyHeaderFrom(request);
        order.setApproved(true);
        order.setApprovedBy(approver);
        order.setApprovedAt(LocalDateTime.now());

        Set<RentOrderItem> kept = new HashSet<>();
        for (RentOrderRequestItem asked : request.getItems()) {
            RentOrderItem line = asked.getRentOrderItem();
            if (line == null) {
                line = new RentOrderItem();
                order.addItem(line);
            }
            line.copyLineFrom(asked);
            kept.add(line);
        }
        List<RentOrderItem> removed = new ArrayList<>(order.getItems());
        removed.removeAll(kept);
        if (!removed.isEmpty()) {
            // older requests pointing at these lines let go of them first, or the delete is refused
            requestItemRepository.detachLines(removed);
            removed.forEach(order::removeItem);
        }

        RentOrder saved = rentOrderRepository.saveAndFlush(order);
        if (creating) {
            auditService.recordCreate(RESOURCE, saved.getUid(), saved.getOrderNo());
        } else {
            auditService.recordUpdate(RESOURCE, saved.getUid(), saved.getOrderNo(), List.of(
                    new AuditChange("order (" + request.getRequestNo() + ")", before, summary(saved))));
        }
        log.info("Rent order {}: orderNo={}, request={}, lines={}", creating ? "created" : "updated",
                saved.getOrderNo(), request.getRequestNo(), saved.getItems().size());

        return saved;
    }

    /**
     * A change to an order cannot undo goods that have already gone out against it: a line that
     * has sent anything stays on the order, keeps its item, and cannot drop below what was sent.
     */
    public void requireConsistentWithDispatch(RentOrder order, RentOrderRequest request) {
        Map<Long, BigDecimal> sent = sentPerLine(order.getItems());
        if (sent.isEmpty()) {
            return;
        }
        Map<Long, RentOrderRequestItem> kept = new HashMap<>();
        for (RentOrderRequestItem asked : request.getItems()) {
            if (asked.getRentOrderItem() != null) {
                kept.put(asked.getRentOrderItem().getId(), asked);
            }
        }
        List<String> problems = new ArrayList<>();
        for (RentOrderItem line : order.getItems()) {
            BigDecimal out = sent.getOrDefault(line.getId(), BigDecimal.ZERO);
            if (out.signum() == 0) {
                continue;
            }
            String name = line.getItem().getItemName();
            RentOrderRequestItem asked = kept.get(line.getId());
            if (asked == null) {
                problems.add(name + " cannot be removed: " + out + " has already gone out");
            } else if (!asked.getItem().getId().equals(line.getItem().getId())) {
                problems.add(name + " cannot be changed to another item: " + out + " has already gone out");
            } else if (asked.getQty().compareTo(out) < 0) {
                problems.add(name + " cannot be cut to " + asked.getQty() + ": " + out + " has already gone out");
            }
        }
        if (!problems.isEmpty()) {
            throw new BadRequestException("Goods already sent out on " + order.getOrderNo() + ": "
                    + String.join("; ", problems));
        }
    }

    /**
     * What has gone out so far against each of these lines, by line id; lines with nothing sent are
     * left out.
     */
    public Map<Long, BigDecimal> sentPerLine(Collection<RentOrderItem> lines) {
        Map<Long, BigDecimal> sent = new HashMap<>();
        if (lines.isEmpty()) {
            return sent;
        }
        List<Long> ids = lines.stream().map(RentOrderItem::getId).toList();
        for (Object[] row : goodsOutwardItemRepository.sentByLineIds(ids)) {
            sent.put((Long) row[0], (BigDecimal) row[1]);
        }
        return sent;
    }

    /**
     * What has come back so far against each of these lines, by line id; lines with nothing back
     * are left out.
     */
    public Map<Long, BigDecimal> returnedPerLine(Collection<RentOrderItem> lines) {
        Map<Long, BigDecimal> returned = new HashMap<>();
        if (lines.isEmpty()) {
            return returned;
        }
        List<Long> ids = lines.stream().map(RentOrderItem::getId).toList();
        for (Object[] row : goodsInwardItemRepository.returnedByLineIds(ids)) {
            returned.put((Long) row[0], (BigDecimal) row[1]);
        }
        return returned;
    }

    /**
     * Accepts either the uid or the order number, e.g. "SR-1" or "sr-1".
     */
    public RentOrder findByRef(String ref) {
        Long id = numberAfter(ref, RentOrder.ORDER_PREFIX);
        if (id != null) {
            return rentOrderRepository.findWithItemsById(id)
                    .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "orderNo", ref));
        }
        return rentOrderRepository.findByUid(ref)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", ref));
    }

    /**
     * The number in "SR-12" (any case), or null when the text is not of that shape.
     */
    static Long numberAfter(String ref, String prefix) {
        if (!ref.toUpperCase(Locale.ROOT).startsWith(prefix)) {
            return null;
        }
        try {
            long id = Long.parseLong(ref.substring(prefix.length()));
            return id > 0 ? id : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // "Customer, 7 days from 2026-11-20, 2 lines, total 5003.00" - what the audit log shows
    private static String summary(RentOrder order) {
        return order.getCustomer().getCustomerName() + ", " + order.getEstimatedDays() + " days from "
                + order.getOrderDate() + (order.getReturnDate() == null ? "" : ", returned " + order.getReturnDate())
                + ", " + order.getItems().size() + " lines, total " + order.getTotalAmount();
    }
}
