package D.A.P.ERP.utils;

import D.A.P.ERP.entity.GoodsInward;
import D.A.P.ERP.entity.GoodsInwardItem;
import D.A.P.ERP.entity.GoodsOutward;
import D.A.P.ERP.entity.GoodsOutwardItem;
import D.A.P.ERP.entity.RentOrderItem;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Works out a rent bill's hiring rows: for every order line, how much was with the customer on
 * which days of the billing period, and what that costs.
 * <p>
 * Every quantity sent on an outward challan is a lot that went out on the challan's date. A
 * return comes off the oldest lot of its order line first, so goods are taken as coming back in
 * the order they went out. Inside the period each lot then gives:
 * <ul>
 *   <li>one row per return that falls in the period: from the later of the challan date and the
 *       period start, to the return date, marked "Returned RC-n" with the return qty</li>
 *   <li>one row for whatever is still out at the end of the period, to the period's last day</li>
 * </ul>
 * A return before the period starts has already ended that quantity's hire, so it gives no row;
 * one after the period ends has not happened yet as far as this period is concerned, so that
 * quantity counts as still out. A challan dated after the period gives nothing.
 * <p>
 * Both ends count: goods out on the 28th and back on the 28th are one day's hire, out on the
 * 28th and still out on the 30th are three. Per day rent is qty x rate, rental charges are per
 * day rent x days, each rounded to paise.
 * <p>
 * Nothing here touches the database: it is handed the order's lines and challans and returns the
 * rows, so the same rows can be shown before saving and saved as the bill.
 */
public final class HiringCalculator {

    private HiringCalculator() {
    }

    /** All the rows of one order line, under one serial number. */
    public record Group(int srNo, RentOrderItem line, List<Row> rows) {

        public BigDecimal totalQty() {
            return rows.stream().map(Row::qty).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        public BigDecimal totalRentalCharges() {
            return rows.stream().map(Row::rentalCharges).reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        public BigDecimal totalReturnQty() {
            return rows.stream().map(Row::returnQty).filter(q -> q != null)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }

    /**
     * One hiring row. {@code returnedOn} is null, and so are {@code remarks} and
     * {@code returnQty}, on a row whose goods are still out at the end of the period.
     */
    public record Row(GoodsOutward challan, BigDecimal qty, LocalDate fromDate, LocalDate toDate,
                      int hiringDays, BigDecimal perDayRent, BigDecimal rentalCharges,
                      GoodsInward returnedOn, String remarks, BigDecimal returnQty) {
    }

    /**
     * @param lines   the order's lines, in the order they are to be numbered
     * @param sent    every outward challan line of the order, oldest first, challan loaded
     * @param back    every return challan line of the order, oldest first, challan loaded
     * @param from    first day of the billing period
     * @param to      last day of the billing period
     * @return a group for every line that had something out during the period, numbered from 1
     */
    public static List<Group> calculate(Collection<RentOrderItem> lines, List<GoodsOutwardItem> sent,
                                        List<GoodsInwardItem> back, LocalDate from, LocalDate to) {
        Map<Long, List<Lot>> lotsByLine = new LinkedHashMap<>();
        for (GoodsOutwardItem out : sent) {
            lotsByLine.computeIfAbsent(out.getRentOrderItem().getId(), id -> new ArrayList<>())
                    .add(new Lot(out.getGoodsOutward(), out.getQty()));
        }
        for (GoodsInwardItem in : back) {
            List<Lot> lots = lotsByLine.get(in.getRentOrderItem().getId());
            if (lots != null) {
                takeOffOldest(lots, in.getGoodsInward(), in.getQty());
            }
        }

        List<Group> groups = new ArrayList<>();
        for (RentOrderItem line : lines) {
            List<Lot> lots = lotsByLine.get(line.getId());
            if (lots == null) {
                continue;
            }
            List<Row> rows = new ArrayList<>();
            for (Lot lot : lots) {
                rows.addAll(rowsOf(lot, line.getRatePerDay(), from, to));
            }
            if (!rows.isEmpty()) {
                groups.add(new Group(groups.size() + 1, line, rows));
            }
        }
        return groups;
    }

    // a return is spread over the lots oldest first; what the lots cannot hold is ignored, as the
    // return challan already refuses to take back more than went out
    private static void takeOffOldest(List<Lot> lots, GoodsInward challan, BigDecimal qty) {
        BigDecimal left = qty;
        for (Lot lot : lots) {
            if (left.signum() <= 0) {
                return;
            }
            BigDecimal take = left.min(lot.unreturned);
            if (take.signum() > 0) {
                lot.returns.add(new Return(challan, take));
                lot.unreturned = lot.unreturned.subtract(take);
                left = left.subtract(take);
            }
        }
    }

    private static List<Row> rowsOf(Lot lot, BigDecimal rate, LocalDate from, LocalDate to) {
        List<Row> rows = new ArrayList<>();
        LocalDate wentOut = lot.challan.getChallanDate();
        if (wentOut.isAfter(to)) {
            return rows;
        }
        LocalDate start = wentOut.isBefore(from) ? from : wentOut;
        BigDecimal outAtEnd = lot.qty;
        for (Return r : lot.returns) {
            LocalDate cameBack = r.challan.getReturnDate();
            if (cameBack.isAfter(to)) {
                continue;
            }
            outAtEnd = outAtEnd.subtract(r.qty);
            if (cameBack.isBefore(from)) {
                continue;
            }
            // a return dated before its challan is a typing slip; it still costs at least the one day
            LocalDate end = cameBack.isBefore(start) ? start : cameBack;
            rows.add(row(lot.challan, r.qty, start, end, rate, r.challan));
        }
        if (outAtEnd.signum() > 0) {
            rows.add(row(lot.challan, outAtEnd, start, to, rate, null));
        }
        return rows;
    }

    private static Row row(GoodsOutward challan, BigDecimal qty, LocalDate fromDate, LocalDate toDate,
                           BigDecimal rate, GoodsInward returnedOn) {
        int days = (int) ChronoUnit.DAYS.between(fromDate, toDate) + 1;
        BigDecimal perDay = qty.multiply(rate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal charges = perDay.multiply(BigDecimal.valueOf(days)).setScale(2, RoundingMode.HALF_UP);
        return new Row(challan, qty, fromDate, toDate, days, perDay, charges, returnedOn,
                returnedOn == null ? null : "Returned " + returnedOn.getChallanNo(),
                returnedOn == null ? null : qty);
    }

    // what went out on one challan line, and which returns have been taken off it
    private static final class Lot {
        final GoodsOutward challan;
        final BigDecimal qty;
        BigDecimal unreturned;
        final List<Return> returns = new ArrayList<>();

        Lot(GoodsOutward challan, BigDecimal qty) {
            this.challan = challan;
            this.qty = qty;
            this.unreturned = qty;
        }
    }

    private record Return(GoodsInward challan, BigDecimal qty) {
    }
}
