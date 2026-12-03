package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.ItemMaster;
import D.A.P.ERP.entity.Stock;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.StockMapper;
import D.A.P.ERP.payload.request.BulkUpdateItem;
import D.A.P.ERP.payload.request.StockCreateRequest;
import D.A.P.ERP.payload.request.StockFilter;
import D.A.P.ERP.payload.request.StockUpdateRequest;
import D.A.P.ERP.payload.response.StockResponse;
import D.A.P.ERP.payload.response.StockSummaryResponse;
import D.A.P.ERP.repo.GoodsInwardItemRepository;
import D.A.P.ERP.repo.GoodsOutwardItemRepository;
import D.A.P.ERP.repo.StockRepository;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Stock per item. Only the total is entered; in stock, reserved, available and in use are worked
 * out by {@link #recalculate} and saved, and it runs whenever something feeding them changes:
 * the total here, a rent order approved or changed, a rent order deleted.
 * <p>
 * Reserved is always counted afresh from the approved rent orders rather than added to and taken
 * from, so it cannot drift away from the orders it stands for.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StockService extends BaseService {

    private static final String RESOURCE = "Stock";

    private final StockRepository stockRepository;
    private final GoodsOutwardItemRepository goodsOutwardItemRepository;
    private final GoodsInwardItemRepository goodsInwardItemRepository;
    private final ItemMasterService itemMasterService;
    private final StockMapper stockMapper;
    private final AuditService auditService;

    @Transactional
    public StockResponse create(StockCreateRequest request) {
        ItemMaster item = itemMasterService.findByUid(request.itemUid());
        if (stockRepository.existsByItem(item)) {
            throw new DuplicateResourceException(RESOURCE, "item", item.getItemName());
        }

        Stock stock = new Stock();
        stock.setItem(item);
        stock.setTotalQty(request.totalQty());
        // orders approved before the stock was entered are already reserved against it
        figuresOf(List.of(item.getId())).getOrDefault(item.getId(), Figures.NONE).applyTo(stock);
        requireNotOverbooked(stock, "The total");

        Stock saved = stockRepository.save(stock);
        auditService.recordCreate(RESOURCE, saved.getUid(), item.getItemName());
        log.info("Stock created: item={}, totalQty={}, reserved={}", item.getItemName(), saved.getTotalQty(),
                saved.getReserved());

        return stockMapper.toResponse(saved);
    }

    public StockResponse getByUid(String uid) {
        return stockMapper.toResponse(findByUid(uid));
    }

    public StockResponse getByItem(String itemUid) {
        Stock stock = stockRepository.findByItemUid(itemUid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "itemUid", itemUid));
        return stockMapper.toResponse(stock);
    }

    /**
     * The stock list, narrowed by any mix of filters, sorted by item name.
     */
    public List<StockResponse> getAll(StockFilter filter) {
        String view = viewOf(filter);
        List<Stock> stocks = stockRepository.findAll(matching(filter).and(inView(view)), BY_ITEM_NAME);
        log.info("Stock fetched: view={}, count={}", view, stocks.size());

        return stockMapper.toResponseList(stocks);
    }

    /**
     * How many rows each tab would show under the same filters, and the column totals of the
     * requested tab. One query: the filtered rows are counted here.
     */
    public StockSummaryResponse summary(StockFilter filter) {
        String view = viewOf(filter);
        List<Stock> rows = stockRepository.findAll(matching(filter), BY_ITEM_NAME);

        StockSummaryResponse.Counts counts = new StockSummaryResponse.Counts(
                rows.size(),
                rows.stream().filter(s -> inView(s, "available")).count(),
                rows.stream().filter(s -> inView(s, "outofstock")).count(),
                rows.stream().filter(s -> inView(s, "reserved")).count(),
                rows.stream().filter(s -> inView(s, "inuse")).count());

        List<Stock> shown = rows.stream().filter(s -> inView(s, view)).toList();
        StockSummaryResponse.Totals totals = new StockSummaryResponse.Totals(
                shown.size(),
                sum(shown, Stock::getTotalQty), sum(shown, Stock::getInStock), sum(shown, Stock::getReserved),
                sum(shown, Stock::getAvailable), sum(shown, Stock::getInUse));

        return new StockSummaryResponse(counts, totals);
    }

    private static final Sort BY_ITEM_NAME = Sort.by("item.itemName");

    /**
     * Every filter but the view, as one query condition. Different filters are ANDed; the values
     * of one list filter are ORed.
     */
    private static Specification<Stock> matching(StockFilter f) {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            Join<Stock, ItemMaster> item = root.join("item");
            // the links are optional on an item, so they are left joins: an item without a color
            // still shows when no color filter is set
            Join<ItemMaster, ?> type = item.join("itemType", JoinType.LEFT);
            Join<ItemMaster, ?> size = item.join("size", JoinType.LEFT);
            Join<ItemMaster, ?> quality = item.join("quality", JoinType.LEFT);
            Join<ItemMaster, ?> color = item.join("color", JoinType.LEFT);
            Join<ItemMaster, ?> unit = item.join("unit", JoinType.LEFT);

            anyOf(where, item.get("uid"), f.itemUid());
            anyOf(where, type.get("uid"), f.itemTypeUid());
            anyOf(where, size.get("uid"), f.sizeUid());
            anyOf(where, quality.get("uid"), f.qualityUid());
            anyOf(where, color.get("uid"), f.colorUid());
            anyOf(where, unit.get("uid"), f.unitUid());

            String status = f.itemStatus() == null ? "active" : f.itemStatus().toLowerCase(Locale.ROOT);
            if (status.equals("active")) {
                where.add(cb.isTrue(item.get("status")));
            } else if (status.equals("inactive")) {
                where.add(cb.isFalse(item.get("status")));
            }

            if (Boolean.TRUE.equals(f.editedOnly())) {
                where.add(cb.isNotNull(root.get("totalQtyEditedAt")));
            }

            if (f.search() != null && !f.search().isBlank()) {
                String pattern = "%" + f.search().trim().toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                where.add(cb.or(
                        cb.like(cb.lower(item.get("itemName")), pattern, '\\'),
                        cb.like(cb.lower(type.get("itemTypeName")), pattern, '\\'),
                        cb.like(cb.lower(size.get("sizeName")), pattern, '\\'),
                        cb.like(cb.lower(quality.get("qualityName")), pattern, '\\'),
                        cb.like(cb.lower(color.get("colorName")), pattern, '\\')));
            }
            return cb.and(where.toArray(new Predicate[0]));
        };
    }

    // one list filter: any of its values. Blank values are ignored, so "?colorUid=" means any color
    private static void anyOf(List<Predicate> where, Path<Object> field, List<String> values) {
        if (values == null) {
            return;
        }
        List<String> cleaned = values.stream()
                .filter(v -> v != null && !v.isBlank())
                .map(String::trim)
                .distinct()
                .toList();
        if (!cleaned.isEmpty()) {
            where.add(field.in(cleaned));
        }
    }

    // the tab, as a query condition
    private static Specification<Stock> inView(String view) {
        return (root, query, cb) -> switch (view) {
            case "available" -> cb.greaterThan(root.get("available"), BigDecimal.ZERO);
            case "outofstock" -> cb.lessThanOrEqualTo(root.get("available"), BigDecimal.ZERO);
            case "reserved" -> cb.greaterThan(root.get("reserved"), BigDecimal.ZERO);
            case "inuse" -> cb.greaterThan(root.get("inUse"), BigDecimal.ZERO);
            default -> cb.conjunction();
        };
    }

    // the same tab, for rows already loaded
    private static boolean inView(Stock s, String view) {
        return switch (view) {
            case "available" -> s.getAvailable().signum() > 0;
            case "outofstock" -> s.getAvailable().signum() <= 0;
            case "reserved" -> s.getReserved().signum() > 0;
            case "inuse" -> s.getInUse().signum() > 0;
            default -> true;
        };
    }

    private static String viewOf(StockFilter f) {
        return f.view() == null ? "all" : f.view().toLowerCase(Locale.ROOT);
    }

    private static BigDecimal sum(List<Stock> rows, Function<Stock, BigDecimal> field) {
        return rows.stream().map(field).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Changes the total; everything worked out from it is worked out again and saved. The total
     * cannot go below what is reserved plus what is in use.
     */
    @Transactional
    public StockResponse updateTotal(String uid, StockUpdateRequest request) {
        Stock stock = findByUid(uid);
        // locked like an approval would lock it, so the two cannot interleave
        stockRepository.lockByItemIds(List.of(stock.getItem().getId()));
        BigDecimal oldTotal = stock.getTotalQty();
        if (oldTotal.compareTo(request.totalQty()) == 0) {
            return stockMapper.toResponse(stock);
        }

        stock.setTotalQty(request.totalQty());
        figuresOf(List.of(stock.getItem().getId()))
                .getOrDefault(stock.getItem().getId(), Figures.NONE).applyTo(stock);
        requireNotOverbooked(stock, "The total");
        stock.setTotalQtyEditedAt(LocalDateTime.now());
        stock.setLastModifiedDate(LocalDateTime.now());

        auditService.recordUpdate(RESOURCE, uid, stock.getItem().getItemName(),
                List.of(new AuditChange("totalQty", oldTotal, request.totalQty())));
        Stock saved = stockRepository.saveAndFlush(stock);
        log.info("Stock total changed: item={}, {} -> {}, available={}", saved.getItem().getItemName(),
                oldTotal, saved.getTotalQty(), saved.getAvailable());

        return stockMapper.toResponse(saved);
    }

    /**
     * Changes the totals of several stock rows at once, each exactly as {@link #updateTotal} would.
     * One transaction: the first row that fails, e.g. a total below what is reserved and in use,
     * rolls back every row before it.
     */
    @Transactional
    public List<StockResponse> updateTotals(List<BulkUpdateItem<StockUpdateRequest>> rows) {
        List<StockResponse> saved = Bulk.update(rows, this::updateTotal);
        log.info("Stock bulk updated: count={}", saved.size());
        return saved;
    }

    /**
     * Only stock nothing is reserved against or out on rent can be deleted.
     */
    @Transactional
    public void deleteByUid(String uid) {
        Stock stock = findByUid(uid);
        if (stock.getReserved().signum() != 0 || stock.getInUse().signum() != 0) {
            throw new BadRequestException("Cannot delete the stock of " + stock.getItem().getItemName()
                    + " because " + stock.getReserved() + " is reserved and " + stock.getInUse() + " is in use");
        }

        auditService.recordDelete(RESOURCE, uid, stock.getItem().getItemName());
        stockRepository.delete(stock);
        log.info("Stock deleted: item={}", stock.getItem().getItemName());
    }

    /**
     * Works the figures out again for these items and saves them. Called after rent orders or
     * challans change, inside the same transaction, so it sees the change.
     *
     * @param enforce true when approving or sending: every item must have stock, and none may end
     *                up with less than nothing available - otherwise this throws and the whole
     *                operation rolls back. False when stock can only go up, e.g. after an order is deleted.
     */
    @Transactional
    public void recalculate(Collection<ItemMaster> items, boolean enforce) {
        if (items.isEmpty()) {
            return;
        }
        Map<Long, ItemMaster> byId = items.stream()
                .collect(Collectors.toMap(ItemMaster::getId, Function.identity(), (a, b) -> a));
        // locked, so two approvals of the same item take turns
        Map<Long, Stock> stocks = stockRepository.lockByItemIds(byId.keySet()).stream()
                .collect(Collectors.toMap(s -> s.getItem().getId(), Function.identity()));
        Map<Long, Figures> figures = figuresOf(byId.keySet());

        List<String> problems = new ArrayList<>();
        // by name, so the message lists the items in the same order every time
        List<ItemMaster> ordered = byId.values().stream()
                .sorted(java.util.Comparator.comparing(ItemMaster::getItemName))
                .toList();
        for (ItemMaster item : ordered) {
            Stock stock = stocks.get(item.getId());
            Figures f = figures.getOrDefault(item.getId(), Figures.NONE);
            if (stock == null) {
                if (enforce && f.any()) {
                    problems.add(item.getItemName() + " has no stock entered");
                }
                continue;
            }
            f.applyTo(stock);
            if (enforce && stock.getAvailable().signum() < 0) {
                problems.add(item.getItemName() + " is short by " + stock.getAvailable().negate()
                        + " (in stock " + stock.getInStock() + ", reserved " + stock.getReserved() + ")");
            }
        }
        if (!problems.isEmpty()) {
            throw new BadRequestException("Not enough stock: " + String.join("; ", problems));
        }
        stockRepository.saveAll(stocks.values());
        log.info("Stock recalculated for {} items", stocks.size());
    }

    /**
     * What the orders and challans say about one item: ordered on approved rent orders, sent out on
     * goods outward challans, and come back on goods inward (return) challans.
     */
    private record Figures(BigDecimal ordered, BigDecimal sent, BigDecimal returned) {

        static final Figures NONE = new Figures(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);

        // reserved is what is ordered and not yet sent; in use is what is out and not yet back
        void applyTo(Stock stock) {
            stock.recalculate(ordered.subtract(sent), sent.subtract(returned));
        }

        boolean any() {
            return ordered.signum() > 0 || sent.signum() > 0;
        }
    }

    /**
     * Counted afresh from rent_order_item and goods_outward_item every time, never added to and
     * taken from, so the stock cannot drift away from the orders and challans it stands for.
     */
    private Map<Long, Figures> figuresOf(Collection<Long> itemIds) {
        Map<Long, BigDecimal> ordered = new HashMap<>();
        for (Object[] row : stockRepository.reservedByItemIds(itemIds)) {
            ordered.put((Long) row[0], (BigDecimal) row[1]);
        }
        Map<Long, BigDecimal> sent = new HashMap<>();
        for (Object[] row : goodsOutwardItemRepository.sentByItemIds(itemIds)) {
            sent.put((Long) row[0], (BigDecimal) row[1]);
        }
        Map<Long, BigDecimal> returned = new HashMap<>();
        for (Object[] row : goodsInwardItemRepository.returnedByItemIds(itemIds)) {
            returned.put((Long) row[0], (BigDecimal) row[1]);
        }
        Map<Long, Figures> result = new HashMap<>();
        for (Long id : itemIds) {
            result.put(id, new Figures(ordered.getOrDefault(id, BigDecimal.ZERO), sent.getOrDefault(id, BigDecimal.ZERO),
                    returned.getOrDefault(id, BigDecimal.ZERO)));
        }
        return result;
    }

    private static void requireNotOverbooked(Stock stock, String what) {
        if (stock.getAvailable().signum() < 0) {
            throw new BadRequestException(what + " of " + stock.getItem().getItemName() + " cannot be "
                    + stock.getTotalQty() + ": " + stock.getReserved() + " is reserved and " + stock.getInUse()
                    + " is in use, so it must be at least " + stock.getReserved().add(stock.getInUse()));
        }
    }

    private Stock findByUid(String uid) {
        return stockRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }
}
