package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.CustomerMaster;
import D.A.P.ERP.entity.ItemMaster;
import D.A.P.ERP.entity.RentOrder;
import D.A.P.ERP.entity.RentOrderItem;
import D.A.P.ERP.entity.RentOrderRequest;
import D.A.P.ERP.entity.RentOrderRequestItem;
import D.A.P.ERP.entity.RoleMaster;
import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.enums.RequestStatus;
import D.A.P.ERP.enums.RequestType;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.RentOrderMapper;
import D.A.P.ERP.payload.request.RejectRequest;
import D.A.P.ERP.payload.request.RentOrderRequestBody;
import D.A.P.ERP.payload.request.RentOrderRequestLine;
import D.A.P.ERP.payload.response.RentOrderRequestResponse;
import D.A.P.ERP.repo.RentOrderRequestRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Rent orders on their way to approval. Anyone logged in raises a request - for a new order or for
 * a change to an approved one - and an ADMIN or SUPER_ADMIN approves or rejects it. Only an
 * approved request touches rent_order and rent_order_item.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RentOrderRequestService extends BaseService {

    private static final String RESOURCE = "Rent order request";

    private final RentOrderRequestRepository requestRepository;
    private final RentOrderService rentOrderService;
    private final CustomerMasterService customerMasterService;
    private final ItemMasterService itemMasterService;
    private final StockService stockService;
    private final RentOrderMapper rentOrderMapper;
    private final AuditService auditService;

    /**
     * Asks for a new order. Nothing is written to rent_order until it is approved.
     */
    @Transactional
    public RentOrderRequestResponse requestNew(RentOrderRequestBody body) {
        RentOrderRequest request = new RentOrderRequest();
        request.setRequestType(RequestType.CREATE);
        fill(request, body);

        return saveNew(request);
    }

    /**
     * Asks for a change to an approved order. The order stays exactly as it is until the change is
     * approved, and only one change per order can wait at a time.
     */
    @Transactional
    public RentOrderRequestResponse requestChange(String orderRef, RentOrderRequestBody body) {
        RentOrder order = rentOrderService.findByRef(orderRef);
        if (requestRepository.existsByRentOrderAndStatus(order, RequestStatus.PENDING)) {
            throw new BadRequestException("A change to " + order.getOrderNo()
                    + " is already waiting for approval; change that request instead of raising another");
        }
        RentOrderRequest request = new RentOrderRequest();
        request.setRequestType(RequestType.UPDATE);
        request.setRentOrder(order);
        fill(request, body);

        return saveNew(request);
    }

    public RentOrderRequestResponse get(String ref) {
        RentOrderRequest request = findByRef(ref);
        log.info("Rent order request fetched: requestNo={}", request.getRequestNo());

        // a pending change comes with the order as it stands, to compare against
        boolean showCurrent = request.getStatus() == RequestStatus.PENDING
                && request.getRequestType() == RequestType.UPDATE && request.getRentOrder() != null;
        return rentOrderMapper.toRequestResponse(request,
                showCurrent ? rentOrderService.get(request.getRentOrder().getUid()) : null);
    }

    /**
     * Newest first; only one status when {@code status} is given, e.g. PENDING for the approval queue.
     */
    public List<RentOrderRequestResponse> getAll(String status) {
        List<RentOrderRequest> requests = status == null
                ? requestRepository.findAllByOrderByIdDesc()
                : requestRepository.findByStatusOrderByIdDesc(parseStatus(status));
        log.info("Rent order requests fetched: status={}, count={}", status, requests.size());

        return rentOrderMapper.toRequestResponseList(requests);
    }

    /**
     * Replaces what a pending request asks for. Only whoever raised it, or an ADMIN or
     * SUPER_ADMIN, can do this.
     */
    @Transactional
    public RentOrderRequestResponse change(String ref, RentOrderRequestBody body) {
        RentOrderRequest request = findPending(ref);
        requireOwnerOrAdmin(request, "change");

        request.getItems().clear();
        fill(request, body);
        request.setLastModifiedDate(LocalDateTime.now());

        auditService.recordUpdate(RESOURCE, request.getUid(), request.getRequestNo(),
                List.of(new AuditChange("request", null, "replaced")));
        RentOrderRequest saved = requestRepository.saveAndFlush(request);
        log.info("Rent order request changed: requestNo={}", saved.getRequestNo());

        return rentOrderMapper.toRequestResponse(saved);
    }

    /**
     * Withdraws a pending request. Only whoever raised it, or an ADMIN or SUPER_ADMIN.
     */
    @Transactional
    public RentOrderRequestResponse cancel(String ref) {
        RentOrderRequest request = findPending(ref);
        requireOwnerOrAdmin(request, "cancel");

        return decide(request, RequestStatus.CANCELLED, null);
    }

    /**
     * Applies the request to rent_order and rent_order_item. ADMIN and SUPER_ADMIN only - the
     * controller checks the role.
     */
    @Transactional
    public RentOrderRequestResponse approve(String ref) {
        RentOrderRequest request = findPending(ref);
        UserMaster approver = requireLogin();

        // things may have changed while it waited: a customer or item switched off since
        checkStillValid(request);

        // every item whose reserved quantity can move: what the request asks for, and on a change
        // what the order holds now (a line dropped frees its quantity)
        Set<ItemMaster> touched = new HashSet<>();
        request.getItems().forEach(line -> touched.add(line.getItem()));
        if (request.getRentOrder() != null) {
            request.getRentOrder().getItems().forEach(line -> touched.add(line.getItem()));
        }

        RentOrder order = rentOrderService.apply(request, approver);
        request.setRentOrder(order);
        // reserves the stock; if any item would go below nothing available this throws and the
        // whole approval is rolled back - the order is not written either
        stockService.recalculate(touched, true);

        return decide(request, RequestStatus.APPROVED, null);
    }

    @Transactional
    public RentOrderRequestResponse reject(String ref, RejectRequest body) {
        RentOrderRequest request = findPending(ref);

        return decide(request, RequestStatus.REJECTED, body.reason().trim());
    }

    private RentOrderRequestResponse decide(RentOrderRequest request, RequestStatus status, String reason) {
        request.setStatus(status);
        request.setDecidedBy(requireLogin());
        request.setDecidedAt(LocalDateTime.now());
        request.setRejectionReason(reason);

        auditService.recordUpdate(RESOURCE, request.getUid(), request.getRequestNo(),
                List.of(new AuditChange("status", RequestStatus.PENDING, status)));
        RentOrderRequest saved = requestRepository.saveAndFlush(request);
        log.info("Rent order request {}: requestNo={}, orderNo={}", status, saved.getRequestNo(),
                saved.getRentOrder() == null ? null : saved.getRentOrder().getOrderNo());

        return rentOrderMapper.toRequestResponse(saved);
    }

    private RentOrderRequestResponse saveNew(RentOrderRequest request) {
        requireLogin();
        RentOrderRequest saved = requestRepository.save(request);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getRequestNo());
        log.info("Rent order request raised: requestNo={}, type={}, orderNo={}, lines={}", saved.getRequestNo(),
                saved.getRequestType(), saved.getRentOrder() == null ? null : saved.getRentOrder().getOrderNo(),
                saved.getItems().size());

        return rentOrderMapper.toRequestResponse(saved);
    }

    /**
     * Fills the request from the body: header first, then every line. What a line leaves out comes
     * from elsewhere - the rate from the item's default rate, the days and the return date from the
     * order - and its amount is always worked out here.
     */
    private void fill(RentOrderRequest request, RentOrderRequestBody body) {
        RentOrder current = request.getRentOrder();

        request.setCustomer(customerFor(body.customerUid(), current));
        request.setEstimatedDays(body.estimatedDays());
        request.setOrderDate(body.orderDate() != null ? body.orderDate() : LocalDate.now());
        request.setReturnDate(body.returnDate());
        requireNotBefore(request.getReturnDate(), request.getOrderDate(), "returnDate");

        Map<String, RentOrderItem> approvedLines = current == null ? Map.of()
                : current.getItems().stream().collect(Collectors.toMap(RentOrderItem::getUid, Function.identity()));
        Set<String> usedLineUids = new HashSet<>();

        for (RentOrderRequestLine asked : body.items()) {
            RentOrderItem existing = null;
            if (asked.lineUid() != null) {
                if (current == null) {
                    throw new BadRequestException("lineUid is only for a change to an approved order; "
                            + "leave it out on a new order");
                }
                existing = approvedLines.get(asked.lineUid());
                if (existing == null) {
                    throw new ResourceNotFoundException("Line of " + current.getOrderNo(), "uid", asked.lineUid());
                }
                if (!usedLineUids.add(asked.lineUid())) {
                    throw new BadRequestException("Line " + asked.lineUid() + " is sent twice");
                }
            }

            ItemMaster item = itemFor(asked.itemUid(), existing);
            BigDecimal rate = asked.ratePerDay() != null ? asked.ratePerDay() : item.getDefaultRate();
            if (rate == null) {
                throw new BadRequestException("Item " + item.getItemName()
                        + " has no default rate, so ratePerDay has to be sent");
            }

            RentOrderRequestItem line = new RentOrderRequestItem();
            line.setRentOrderItem(existing);
            line.setItem(item);
            line.setQty(asked.qty());
            line.setRatePerDay(rate);
            line.setEstimatedDays(asked.estimatedDays() != null ? asked.estimatedDays() : request.getEstimatedDays());
            line.setReturnDate(asked.returnDate() != null ? asked.returnDate() : request.getReturnDate());
            requireNotBefore(line.getReturnDate(), request.getOrderDate(), "returnDate of " + item.getItemName());
            line.recalculateAmount();
            request.addItem(line);
        }
        if (current != null) {
            // refused here already rather than only at approval, so whoever asks finds out now
            rentOrderService.requireConsistentWithDispatch(current, request);
        }
    }

    /**
     * Run again at approval: a customer or item switched off while the request waited cannot go
     * onto the order, unless the order already had it.
     */
    private void checkStillValid(RentOrderRequest request) {
        customerFor(request.getCustomer().getUid(), request.getRentOrder());
        for (RentOrderRequestItem line : request.getItems()) {
            itemFor(line.getItem().getUid(), line.getRentOrderItem());
        }
    }

    // a switched-off customer or item stays on the orders it is already on, but cannot be put on
    // a new order, or onto an order or line that did not have it

    private CustomerMaster customerFor(String uid, RentOrder current) {
        CustomerMaster customer = customerMasterService.findByUid(uid);
        boolean alreadyOnOrder = current != null && current.getCustomer().getUid().equals(uid);
        if (!customer.isStatus() && !alreadyOnOrder) {
            throw new BadRequestException("Customer " + customer.getCustomerName() + " is switched off");
        }
        return customer;
    }

    private ItemMaster itemFor(String uid, RentOrderItem existing) {
        ItemMaster item = itemMasterService.findByUid(uid);
        boolean alreadyOnLine = existing != null && existing.getItem().getUid().equals(uid);
        if (!item.isStatus() && !alreadyOnLine) {
            throw new BadRequestException("Item " + item.getItemName() + " is switched off");
        }
        return item;
    }

    private RentOrderRequest findPending(String ref) {
        RentOrderRequest request = findByRef(ref);
        if (request.getStatus() != RequestStatus.PENDING) {
            throw new BadRequestException(request.getRequestNo() + " is already "
                    + request.getStatus().name().toLowerCase(Locale.ROOT) + " and cannot change");
        }
        return request;
    }

    /**
     * Accepts either the uid or the request number, e.g. "RQ-1" or "rq-1".
     */
    private RentOrderRequest findByRef(String ref) {
        Long id = RentOrderService.numberAfter(ref, RentOrderRequest.REQUEST_PREFIX);
        if (id != null) {
            return requestRepository.findWithItemsById(id)
                    .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "requestNo", ref));
        }
        return requestRepository.findByUid(ref)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", ref));
    }

    private void requireOwnerOrAdmin(RentOrderRequest request, String action) {
        UserMaster user = requireLogin();
        boolean owner = request.getCreatedBy().map(by -> by.getId().equals(user.getId())).orElse(false);
        String role = user.getRole().getRoleName();
        boolean admin = RoleMaster.SUPER_ADMIN.equals(role) || RoleMaster.ADMIN.equals(role);
        if (!owner && !admin) {
            throw new AccessDeniedException("Only whoever raised " + request.getRequestNo()
                    + ", or an admin, can " + action + " it");
        }
    }

    private static UserMaster requireLogin() {
        UserMaster user = getCurrentUser();
        if (user == null) {
            throw new AuthenticationCredentialsNotFoundException("Login is required");
        }
        return user;
    }

    private static RequestStatus parseStatus(String status) {
        try {
            return RequestStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("status must be one of PENDING, APPROVED, REJECTED, CANCELLED");
        }
    }

    private static void requireNotBefore(LocalDate date, LocalDate orderDate, String field) {
        if (date != null && date.isBefore(orderDate)) {
            throw new BadRequestException(field + " " + date + " is before the order date " + orderDate);
        }
    }
}
