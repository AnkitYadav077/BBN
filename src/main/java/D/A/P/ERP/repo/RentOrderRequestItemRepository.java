package D.A.P.ERP.repo;

import D.A.P.ERP.entity.ItemMaster;
import D.A.P.ERP.entity.RentOrder;
import D.A.P.ERP.entity.RentOrderItem;
import D.A.P.ERP.entity.RentOrderRequestItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;

public interface RentOrderRequestItemRepository extends JpaRepository<RentOrderRequestItem, Long> {

    // asked before an item is deleted
    boolean existsByItem(ItemMaster item);

    // when an approved edit removes lines, older requests that pointed at them stop doing so;
    // they keep their own copy of what the line was
    @Modifying
    @Query("update RentOrderRequestItem l set l.rentOrderItem = null where l.rentOrderItem in :lines")
    void detachLines(@Param("lines") Collection<RentOrderItem> lines);

    // when an approved order is deleted, request lines stop pointing at its lines
    @Modifying
    @Query("""
            update RentOrderRequestItem l set l.rentOrderItem = null
            where l.rentOrderItem in (select i from RentOrderItem i where i.rentOrder = :order)""")
    void detachFrom(@Param("order") RentOrder order);
}
