package D.A.P.ERP.service;

import D.A.P.ERP.entity.Bill;
import D.A.P.ERP.entity.BillExpense;
import D.A.P.ERP.entity.BillLine;
import D.A.P.ERP.entity.CustomerMaster;
import D.A.P.ERP.entity.GoodsInwardItem;
import D.A.P.ERP.entity.GoodsOutwardItem;
import D.A.P.ERP.entity.ItemMaster;
import D.A.P.ERP.entity.RentOrder;
import D.A.P.ERP.entity.RentOrderItem;
import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.enums.DiscountType;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.payload.request.BillCreateRequest;
import D.A.P.ERP.payload.request.BillExpenseRequest;
import D.A.P.ERP.payload.response.BillHiringGroup;
import D.A.P.ERP.payload.response.BillOrderResponse;
import D.A.P.ERP.payload.response.BillPreviewResponse;
import D.A.P.ERP.payload.response.BillResponse;
import D.A.P.ERP.payload.response.BillSummaryResponse;
import D.A.P.ERP.repo.BillRepository;
import D.A.P.ERP.repo.GoodsInwardItemRepository;
import D.A.P.ERP.repo.GoodsOutwardItemRepository;
import D.A.P.ERP.repo.RentOrderRepository;
import D.A.P.ERP.utils.HiringCalculator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Rent bills. The screen: pick an order from {@link #orders()}, see the hiring detail for a period
 * from {@link #preview}, add discount, GST and other expenses, and save with {@link #create}.
 * <p>
 * The hiring rows are worked out from the order's outward and return challans by
 * {@link HiringCalculator}; the preview and the saved bill use the same rows. A saved bill keeps
 * its own copy of every row and amount, so it never changes afterwards.
 * <p>
 * An order is billed day after day: its first bill starts on the order date, and every later bill
 * on the day after the last one ends - nothing left out, nothing billed twice. Billed up to
 * 20 November, the next bill starts on 21 November: 24 November is refused (21 to 23 would be
 * missed) and so is 15 November (billed twice). A bill runs to today at the latest. Only the last
 * bill of an order can be deleted, so no gap can open up behind it.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BillService extends BaseService {

    private static final String RESOURCE = "Bill";
    private static final String ORDER = "Rent order";
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    // a longer period is almost certainly a typing slip in the year
    private static final long MAX_PERIOD_DAYS = 366;
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    private final BillRepository billRepository;
    private final RentOrderRepository rentOrderRepository;
    private final GoodsOutwardItemRepository goodsOutwardItemRepository;
    private final GoodsInwardItemRepository goodsInwardItemRepository;
    private final AuditService auditService;

    /**
     * Every rent order, newest first, with just what the dropdown shows and where its billing has
     * got to.
     */
    public List<BillOrderResponse> orders() {
        Map<Long, LocalDate> lastBilled = new HashMap<>();
        for (Object[] row : billRepository.lastBilledPerOrder()) {
            lastBilled.put((Long) row[0], (LocalDate) row[1]);
        }
        List<BillOrderResponse> orders = rentOrderRepository.findForBillingDropdown().stream()
                .map(row -> {
                    Long id = (Long) row[0];
                    LocalDate orderDate = (LocalDate) row[2];
                    LocalDate last = lastBilled.get(id);
                    return new BillOrderResponse(RentOrder.orderNo(id), (String) row[1], (String) row[3],
                            orderDate, last, last == null ? orderDate : last.plusDays(1));
                }).toList();
        log.info("Orders for billing fetched: count={}", orders.size());

        return orders;
    }

    /**
     * The hiring detail of one order for one period, before anything is saved. The period starts
     * on the first unbilled day; without {@code to} it runs to the end of that month, or to today
     * if that comes first. {@code from} may be sent, but it must be that first unbilled day.
     */
    public BillPreviewResponse preview(String orderRef, LocalDate from, LocalDate to) {
        RentOrder order = findOrder(orderRef);
        Optional<Bill> last = billRepository.findFirstByRentOrderIdOrderByPeriodToDesc(order.getId());
        LocalDate nextFrom = nextFrom(order, last);
        LocalDate today = today();

        LocalDate periodFrom = from != null ? from : nextFrom;
        LocalDate periodTo = to != null ? to : earlier(periodFrom.with(TemporalAdjusters.lastDayOfMonth()), today);
        requireBillablePeriod(order, last, periodFrom, periodTo);

        List<GoodsOutwardItem> sent = goodsOutwardItemRepository.findForBilling(order.getId());
        List<GoodsInwardItem> back = goodsInwardItemRepository.findForBilling(order.getId());
        List<HiringCalculator.Group> groups = HiringCalculator.calculate(order.getItems(), sent, back,
                periodFrom, periodTo);
        List<BillHiringGroup> items = groups.stream().map(BillService::toGroup).toList();
        log.info("Bill preview: orderNo={}, period={}..{}, lines={}", order.getOrderNo(), periodFrom, periodTo,
                items.size());

        return new BillPreviewResponse(order.getOrderNo(), order.getUid(), order.getCustomer().getCustomerName(),
                order.getCustomer().getUid(), order.getOrderDate(),
                last.map(b -> new BillPreviewResponse.LastBill(b.getBillNo(), b.getUid(), b.getPeriodFrom(),
                        b.getPeriodTo())).orElse(null),
                nextFrom, periodFrom, periodTo, items, rentalCharges(groups), orderSummary(order, sent, back));
    }

    /**
     * Every line of the order, ordered, sent and returned so far - counted from the challans
     * already loaded for the hiring rows, so it costs no query of its own.
     */
    private static List<BillPreviewResponse.OrderLine> orderSummary(RentOrder order, List<GoodsOutwardItem> sent,
                                                                    List<GoodsInwardItem> back) {
        Map<Long, BigDecimal> out = new HashMap<>();
        sent.forEach(s -> out.merge(s.getRentOrderItem().getId(), s.getQty(), BigDecimal::add));
        Map<Long, BigDecimal> in = new HashMap<>();
        back.forEach(b -> in.merge(b.getRentOrderItem().getId(), b.getQty(), BigDecimal::add));

        return order.getItems().stream().map(line -> {
            ItemMaster item = line.getItem();
            BigDecimal outQty = out.getOrDefault(line.getId(), BigDecimal.ZERO);
            BigDecimal inQty = in.getOrDefault(line.getId(), BigDecimal.ZERO);
            return new BillPreviewResponse.OrderLine(line.getUid(), item.getItemName(), item.getUid(),
                    item.getUnit() == null ? null : item.getUnit().getUnitName(), line.getQty(), outQty, inQty,
                    outQty.subtract(inQty), line.getQty().subtract(outQty));
        }).toList();
    }

    /**
     * Saves one bill. The order row is locked first, so two bills of the same order are saved one
     * after the other and the second one's overlap check sees the first.
     */
    @Transactional
    public BillResponse create(BillCreateRequest request) {
        RentOrder order = findOrder(request.orderRef());
        rentOrderRepository.lockById(order.getId());
        // read after the lock, so a bill saved a moment ago by someone else is seen
        requireBillablePeriod(order, billRepository.findFirstByRentOrderIdOrderByPeriodToDesc(order.getId()),
                request.periodFrom(), request.periodTo());

        List<HiringCalculator.Group> groups = hiring(order, request.periodFrom(), request.periodTo());
        if (groups.isEmpty()) {
            throw new BadRequestException("Nothing of " + order.getOrderNo() + " was with the customer from "
                    + request.periodFrom() + " to " + request.periodTo() + ", so there is nothing to bill");
        }

        Bill bill = new Bill();
        bill.setRentOrder(order);
        copyCustomer(bill, order.getCustomer());
        bill.setPeriodFrom(request.periodFrom());
        bill.setPeriodTo(request.periodTo());
        addLines(bill, groups);
        addExpenses(bill, request.expenses());
        price(bill, rentalCharges(groups), request.discountType(), request.discountValue(), request.gstPercent());

        // IDENTITY gives the id on insert; the bill number is made from it, so it is unique
        Bill saved = billRepository.save(bill);
        saved.setBillNo(Bill.BILL_PREFIX + saved.getId());
        billRepository.flush();

        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getBillNo());
        log.info("Bill made: billNo={}, orderNo={}, period={}..{}, rows={}, total={}", saved.getBillNo(),
                order.getOrderNo(), saved.getPeriodFrom(), saved.getPeriodTo(), saved.getLines().size(),
                saved.getBillTotal());

        return toResponse(saved);
    }

    /**
     * The bill register, newest first; only one order's bills when {@code orderRef} is given.
     */
    public List<BillSummaryResponse> getAll(String orderRef) {
        List<Bill> bills = orderRef == null || orderRef.isBlank()
                ? billRepository.findAllByOrderByIdDesc()
                : billRepository.findByRentOrderOrderByIdDesc(findOrder(orderRef));
        log.info("Bills fetched: orderRef={}, count={}", orderRef, bills.size());

        return bills.stream().map(BillService::toSummary).toList();
    }

    /**
     * One bill as it is printed, by its uid or its number, e.g. "BL-1".
     */
    public BillResponse get(String ref) {
        return toResponse(findBill(ref));
    }

    /**
     * Deletes the last bill of an order. Its days become free to bill again; an earlier bill is
     * refused, as it would leave a gap.
     */
    @Transactional
    public void delete(String ref) {
        Bill bill = findBill(ref);
        RentOrder order = bill.getRentOrder();
        rentOrderRepository.lockById(order.getId());
        // bills follow on day after day, so taking one out of the middle would leave a gap that
        // could never be billed again
        Bill last = billRepository.findFirstByRentOrderIdOrderByPeriodToDesc(order.getId()).orElseThrow();
        if (!last.getId().equals(bill.getId())) {
            throw new BadRequestException("Only the last bill of " + order.getOrderNo() + " can be deleted, which is "
                    + last.getBillNo() + " (" + last.getPeriodFrom() + " to " + last.getPeriodTo() + "); delete "
                    + last.getBillNo() + " first, then " + bill.getBillNo());
        }
        auditService.recordDelete(RESOURCE, bill.getUid(), bill.getBillNo());
        billRepository.delete(bill);
        log.info("Bill deleted: billNo={}, orderNo={}, period={}..{}", bill.getBillNo(),
                bill.getRentOrder().getOrderNo(), bill.getPeriodFrom(), bill.getPeriodTo());
    }

    // ------------------------------------------------------------------ rules

    /**
     * Refuses a challan dated inside a period the order has already been billed for: it would
     * change what that bill should say, and a saved bill never changes. The caller must hold the
     * order's lock, the same one a bill takes, so a bill and a challan cannot slip past each other.
     *
     * @param what "challanDate" or "returnDate", for the message
     */
    public void requireNotBilled(RentOrder order, LocalDate date, String what) {
        List<Bill> billed = billRepository.findOverlapping(order.getId(), date, date);
        if (!billed.isEmpty()) {
            Bill bill = billed.getFirst();
            throw new BadRequestException(what + " " + date + " falls in " + bill.getBillNo() + ", which already bills "
                    + order.getOrderNo() + " from " + bill.getPeriodFrom() + " to " + bill.getPeriodTo()
                    + "; delete " + bill.getBillNo() + " first, or date the challan outside that period");
        }
    }

    /**
     * An order is billed day after day with nothing left out and nothing billed twice: its first
     * bill starts on the order date, every later one on the day after the last one ends. And only
     * days that have come are billed: the period ends today at the latest.
     */
    private void requireBillablePeriod(RentOrder order, Optional<Bill> last, LocalDate from, LocalDate to) {
        LocalDate nextFrom = nextFrom(order, last);
        LocalDate today = today();
        String billedSoFar = last.map(b -> order.getOrderNo() + " is billed up to " + b.getPeriodTo() + " on "
                + b.getBillNo()).orElse(order.getOrderNo() + " has no bill yet and was ordered on " + order.getOrderDate());

        if (nextFrom.isAfter(today)) {
            throw new BadRequestException("Nothing to bill yet: " + billedSoFar + ", and today is " + today);
        }
        if (!from.equals(nextFrom)) {
            throw new BadRequestException(billedSoFar + ", so its next bill must start on " + nextFrom
                    + (from.isAfter(nextFrom)
                    ? "; starting on " + from + " would leave " + nextFrom + " to " + from.minusDays(1) + " unbilled"
                    : "; starting on " + from + " would bill days twice"));
        }
        if (to.isBefore(from)) {
            throw new BadRequestException("periodTo " + to + " is before periodFrom " + from);
        }
        if (to.isAfter(today)) {
            throw new BadRequestException("periodTo " + to + " is in the future; a bill can run to today, "
                    + today + ", at the latest");
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_PERIOD_DAYS) {
            throw new BadRequestException("A billing period cannot be longer than " + MAX_PERIOD_DAYS + " days");
        }
    }

    // today where the business is: the server runs in UTC, which is still yesterday until 05:30 IST
    private static LocalDate today() {
        return LocalDate.now(BUSINESS_ZONE);
    }

    private static LocalDate earlier(LocalDate a, LocalDate b) {
        return a.isBefore(b) ? a : b;
    }

    // the day after the last bill ends, or the order date before the first bill
    private static LocalDate nextFrom(RentOrder order, Optional<Bill> last) {
        return last.map(b -> b.getPeriodTo().plusDays(1)).orElse(order.getOrderDate());
    }

    private List<HiringCalculator.Group> hiring(RentOrder order, LocalDate from, LocalDate to) {
        return HiringCalculator.calculate(order.getItems(),
                goodsOutwardItemRepository.findForBilling(order.getId()),
                goodsInwardItemRepository.findForBilling(order.getId()), from, to);
    }

    private static BigDecimal rentalCharges(List<HiringCalculator.Group> groups) {
        return groups.stream().map(HiringCalculator.Group::totalRentalCharges)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Fills in the discount, GST and totals. The discount comes off the rental charges, GST is on
     * what is left, and the other expenses are added after GST.
     */
    private static void price(Bill bill, BigDecimal rental, DiscountType type, BigDecimal value, BigDecimal gstPercent) {
        BigDecimal discount = BigDecimal.ZERO;
        if (type == null) {
            if (value != null && value.signum() > 0) {
                throw new BadRequestException("discountType (PERCENT or AMOUNT) is needed with a discountValue");
            }
            value = null;
        } else {
            if (value == null) {
                throw new BadRequestException("discountValue is needed with discountType " + type);
            }
            discount = switch (type) {
                case PERCENT -> {
                    if (value.compareTo(HUNDRED) > 0) {
                        throw new BadRequestException("A PERCENT discount cannot be more than 100");
                    }
                    yield percentOf(rental, value);
                }
                case AMOUNT -> {
                    if (value.compareTo(rental) > 0) {
                        throw new BadRequestException("The discount " + value
                                + " cannot be more than the rental charges " + rental);
                    }
                    yield value.setScale(2, RoundingMode.HALF_UP);
                }
            };
        }
        BigDecimal gst = gstPercent == null ? BigDecimal.ZERO : gstPercent;
        BigDecimal taxable = rental.subtract(discount);
        BigDecimal gstAmount = percentOf(taxable, gst);
        BigDecimal expenses = bill.getExpenses().stream().map(BillExpense::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        bill.setRentalCharges(rental);
        bill.setDiscountType(type);
        bill.setDiscountValue(value);
        bill.setDiscountAmount(discount);
        bill.setTaxableAmount(taxable);
        bill.setGstPercent(gst);
        bill.setGstAmount(gstAmount);
        bill.setOtherExpensesTotal(expenses);
        bill.setBillTotal(taxable.add(gstAmount).add(expenses));
    }

    private static BigDecimal percentOf(BigDecimal amount, BigDecimal percent) {
        return amount.multiply(percent).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    // ------------------------------------------------------------------ building the bill

    private static void copyCustomer(Bill bill, CustomerMaster customer) {
        bill.setCustomer(customer);
        bill.setCustomerName(customer.getCustomerName());
        bill.setBillingAddress(customer.getBillingAddress());
        bill.setBillingCity(customer.getBillingCity());
        bill.setBillingState(customer.getBillingState());
        bill.setBillingPin(customer.getBillingPin());
        bill.setBillingGstin(customer.getBillingGstin());
        bill.setPhone(customer.getPhone());
        bill.setEmail(customer.getEmail());
    }

    private static void addLines(Bill bill, List<HiringCalculator.Group> groups) {
        int order = 0;
        for (HiringCalculator.Group group : groups) {
            RentOrderItem orderLine = group.line();
            ItemMaster item = orderLine.getItem();
            for (HiringCalculator.Row row : group.rows()) {
                BillLine line = new BillLine();
                line.setSrNo(group.srNo());
                line.setLineOrder(++order);
                line.setRentOrderItem(orderLine);
                line.setItem(item);
                line.setItemName(item.getItemName());
                line.setUnitName(item.getUnit() == null ? null : item.getUnit().getUnitName());
                line.setRate(orderLine.getRatePerDay());
                line.setGoodsOutward(row.challan());
                line.setChallanNo(row.challan().getChallanNo());
                line.setChallanDate(row.challan().getChallanDate());
                line.setQty(row.qty());
                line.setFromDate(row.fromDate());
                line.setToDate(row.toDate());
                line.setHiringDays(row.hiringDays());
                line.setPerDayRent(row.perDayRent());
                line.setRentalCharges(row.rentalCharges());
                line.setGoodsInward(row.returnedOn());
                line.setRemarks(row.remarks());
                line.setReturnQty(row.returnQty());
                bill.addLine(line);
            }
        }
    }

    private static void addExpenses(Bill bill, List<BillExpenseRequest> requests) {
        if (requests == null) {
            return;
        }
        int order = 0;
        for (BillExpenseRequest request : requests) {
            BillExpense expense = new BillExpense();
            expense.setExpenseName(request.name().trim());
            expense.setAmount(request.amount().setScale(2, RoundingMode.HALF_UP));
            expense.setLineOrder(++order);
            bill.addExpense(expense);
        }
    }

    // ------------------------------------------------------------------ lookups

    private RentOrder findOrder(String ref) {
        Long id = RentOrderService.numberAfter(ref, RentOrder.ORDER_PREFIX);
        if (id != null) {
            return rentOrderRepository.findForBillingById(id)
                    .orElseThrow(() -> new ResourceNotFoundException(ORDER, "orderNo", ref));
        }
        return rentOrderRepository.findForBillingByUid(ref)
                .orElseThrow(() -> new ResourceNotFoundException(ORDER, "uid", ref));
    }

    private Bill findBill(String ref) {
        return ref.toUpperCase(Locale.ROOT).startsWith(Bill.BILL_PREFIX)
                ? billRepository.findByBillNoIgnoreCase(ref)
                        .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "billNo", ref))
                : billRepository.findByUid(ref)
                        .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", ref));
    }

    // ------------------------------------------------------------------ responses

    private static BillHiringGroup toGroup(HiringCalculator.Group group) {
        ItemMaster item = group.line().getItem();
        List<BillHiringGroup.Row> rows = group.rows().stream().map(r -> new BillHiringGroup.Row(
                r.challan().getChallanNo(), r.challan().getChallanDate(), r.qty(), r.fromDate(), r.toDate(),
                r.hiringDays(), r.perDayRent(), r.rentalCharges(), r.remarks(), r.returnQty())).toList();
        return new BillHiringGroup(group.srNo(), item.getItemName(), item.getUid(),
                item.getUnit() == null ? null : item.getUnit().getUnitName(), group.line().getRatePerDay(), rows,
                group.totalQty(), group.totalRentalCharges(), group.totalReturnQty());
    }

    // a saved bill's rows, put back under their serial numbers
    private static List<BillHiringGroup> groupsOf(List<BillLine> lines) {
        Map<Integer, List<BillLine>> bySrNo = new LinkedHashMap<>();
        for (BillLine line : lines) {
            bySrNo.computeIfAbsent(line.getSrNo(), n -> new ArrayList<>()).add(line);
        }
        List<BillHiringGroup> groups = new ArrayList<>();
        for (List<BillLine> group : bySrNo.values()) {
            BillLine first = group.getFirst();
            List<BillHiringGroup.Row> rows = group.stream().map(l -> new BillHiringGroup.Row(
                    l.getChallanNo(), l.getChallanDate(), l.getQty(), l.getFromDate(), l.getToDate(),
                    l.getHiringDays(), l.getPerDayRent(), l.getRentalCharges(), l.getRemarks(),
                    l.getReturnQty())).toList();
            groups.add(new BillHiringGroup(first.getSrNo(), first.getItemName(), first.getItem().getUid(),
                    first.getUnitName(), first.getRate(), rows,
                    sum(group, BillLine::getQty), sum(group, BillLine::getRentalCharges),
                    sum(group, l -> l.getReturnQty() == null ? BigDecimal.ZERO : l.getReturnQty())));
        }
        return groups;
    }

    private static BigDecimal sum(List<BillLine> lines, java.util.function.Function<BillLine, BigDecimal> f) {
        return lines.stream().map(f).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BillResponse toResponse(Bill b) {
        RentOrder order = b.getRentOrder();
        BillResponse.BilledTo billedTo = new BillResponse.BilledTo(b.getCustomerName(), b.getCustomer().getUid(),
                b.getBillingAddress(), b.getBillingCity(), b.getBillingState(), b.getBillingPin(),
                b.getBillingGstin(), b.getPhone(), b.getEmail());
        List<BillResponse.Expense> expenses = b.getExpenses().stream()
                .map(e -> new BillResponse.Expense(e.getUid(), e.getExpenseName(), e.getAmount())).toList();
        return new BillResponse(b.getBillNo(), b.getUid(), order.getOrderNo(), order.getUid(), order.getOrderDate(),
                billedTo, b.getPeriodFrom(), b.getPeriodTo(), groupsOf(b.getLines()), b.getRentalCharges(),
                b.getDiscountType(), b.getDiscountValue(), b.getDiscountAmount(), b.getTaxableAmount(),
                b.getGstPercent(), b.getGstAmount(), expenses, b.getOtherExpensesTotal(), b.getBillTotal(),
                b.getCreatedBy().map(UserMaster::getUsername).orElse(null), b.getCreatedDate().orElse(null));
    }

    private static BillSummaryResponse toSummary(Bill b) {
        RentOrder order = b.getRentOrder();
        return new BillSummaryResponse(b.getBillNo(), b.getUid(), order.getOrderNo(), order.getUid(),
                b.getCustomerName(), b.getPeriodFrom(), b.getPeriodTo(), b.getRentalCharges(), b.getDiscountAmount(),
                b.getOtherExpensesTotal(), b.getGstPercent(), b.getGstAmount(), b.getBillTotal(),
                b.getCreatedDate().orElse(null),
                b.getCreatedBy().map(UserMaster::getUsername).orElse(null));
    }
}
