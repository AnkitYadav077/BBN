package D.A.P.ERP.repo;

import D.A.P.ERP.entity.ItemMaster;
import D.A.P.ERP.entity.Stock;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StockRepository extends JpaRepository<Stock, Long>, JpaSpecificationExecutor<Stock> {

    // the item and every master it links to are shown in the response, so they are fetched in
    // the same query rather than one query per row and per link
    @EntityGraph(attributePaths = {"item", "item.itemType", "item.unit", "item.quality", "item.size", "item.color"})
    Optional<Stock> findByUid(String uid);

    @EntityGraph(attributePaths = {"item", "item.itemType", "item.unit", "item.quality", "item.size", "item.color"})
    Optional<Stock> findByItemUid(String itemUid);

    @EntityGraph(attributePaths = {"item", "item.itemType", "item.unit", "item.quality", "item.size", "item.color"})
    @Override
    List<Stock> findAll();

    // the filtered list behind GET /api/v1/stocks
    @EntityGraph(attributePaths = {"item", "item.itemType", "item.unit", "item.quality", "item.size", "item.color"})
    @Override
    List<Stock> findAll(Specification<Stock> spec, Sort sort);

    boolean existsByItem(ItemMaster item);

    /**
     * The stock rows of these items, locked until the transaction ends. Two approvals for the same
     * item therefore run one after the other, and the second sees what the first reserved - so
     * together they can never promise more than there is.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = "item")
    @Query("select s from Stock s where s.item.id in :itemIds")
    List<Stock> lockByItemIds(@Param("itemIds") Collection<Long> itemIds);

    /**
     * Ordered per item: the quantity on approved rent orders. Every row in rent_order is approved,
     * so this is every line. Reserved is this minus what has gone out on challans.
     * Rows are [itemId, sum].
     */
    @Query("""
            select i.item.id, sum(i.qty) from RentOrderItem i
            where i.item.id in :itemIds
            group by i.item.id""")
    List<Object[]> reservedByItemIds(@Param("itemIds") Collection<Long> itemIds);
}
