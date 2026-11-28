package D.A.P.ERP.repo;

import D.A.P.ERP.entity.GoodsOutwardItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface GoodsOutwardItemRepository extends JpaRepository<GoodsOutwardItem, Long> {

    /**
     * What has gone out so far per rent order line. Rows are [rentOrderItemId, sum].
     */
    @Query("""
            select g.rentOrderItem.id, sum(g.qty) from GoodsOutwardItem g
            where g.rentOrderItem.id in :lineIds
            group by g.rentOrderItem.id""")
    List<Object[]> sentByLineIds(@Param("lineIds") Collection<Long> lineIds);

    /**
     * What has gone out so far per item - the stock's in use. Rows are [itemId, sum].
     */
    @Query("""
            select g.item.id, sum(g.qty) from GoodsOutwardItem g
            where g.item.id in :itemIds
            group by g.item.id""")
    List<Object[]> sentByItemIds(@Param("itemIds") Collection<Long> itemIds);
}
