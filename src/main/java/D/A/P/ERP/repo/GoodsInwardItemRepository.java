package D.A.P.ERP.repo;

import D.A.P.ERP.entity.GoodsInwardItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface GoodsInwardItemRepository extends JpaRepository<GoodsInwardItem, Long> {

    /**
     * What has come back so far per rent order line. Rows are [rentOrderItemId, sum].
     */
    @Query("""
            select g.rentOrderItem.id, sum(g.qty) from GoodsInwardItem g
            where g.rentOrderItem.id in :lineIds
            group by g.rentOrderItem.id""")
    List<Object[]> returnedByLineIds(@Param("lineIds") Collection<Long> lineIds);

    /**
     * What has come back so far per item - taken off the stock's in use. Rows are [itemId, sum].
     */
    @Query("""
            select g.item.id, sum(g.qty) from GoodsInwardItem g
            where g.item.id in :itemIds
            group by g.item.id""")
    List<Object[]> returnedByItemIds(@Param("itemIds") Collection<Long> itemIds);

    /**
     * Every line returned on the order's return challans, with its challan, in the order they came
     * back: return date, then challan, then line.
     */
    @Query("""
            select g from GoodsInwardItem g join fetch g.goodsInward r
            where r.rentOrder.id = :orderId
            order by r.returnDate, r.id, g.id""")
    List<GoodsInwardItem> findForBilling(@Param("orderId") Long orderId);
}
