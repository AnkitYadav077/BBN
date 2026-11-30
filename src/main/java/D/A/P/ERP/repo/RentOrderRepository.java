package D.A.P.ERP.repo;

import D.A.P.ERP.entity.CustomerMaster;
import D.A.P.ERP.entity.RentOrder;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RentOrderRepository extends JpaRepository<RentOrder, Long> {

    // the customer, the approver, every line and each line's item are in the response, so they
    // are fetched in the same query rather than one query per order and per line
    @EntityGraph(attributePaths = {"customer", "approvedBy", "items", "items.item", "items.item.size"})
    Optional<RentOrder> findByUid(String uid);

    // looked up by the number in "SR-1"
    @EntityGraph(attributePaths = {"customer", "approvedBy", "items", "items.item", "items.item.size"})
    Optional<RentOrder> findWithItemsById(Long id);

    @EntityGraph(attributePaths = {"customer", "approvedBy", "items", "items.item", "items.item.size"})
    @Override
    List<RentOrder> findAll();

    boolean existsByCustomer(CustomerMaster customer);

    // billing: the customer for the "billed to" block, every line with its item and unit for the
    // hiring rows - one query
    @EntityGraph(attributePaths = {"customer", "items", "items.item", "items.item.unit"})
    Optional<RentOrder> findForBillingById(Long id);

    @EntityGraph(attributePaths = {"customer", "items", "items.item", "items.item.unit"})
    Optional<RentOrder> findForBillingByUid(String uid);

    /**
     * Every order for the bill screen's dropdown, newest first, with nothing loaded but what it
     * shows. Rows are [id, uid, orderDate, customerName].
     */
    @Query("""
            select o.id, o.uid, o.orderDate, c.customerName from RentOrder o join o.customer c
            order by o.id desc""")
    List<Object[]> findForBillingDropdown();

    /**
     * Id and uid of every order with something still to send - more ordered than has gone out on
     * challans - oldest first. Nothing else is loaded: this feeds a dropdown. Rows are [id, uid].
     */
    @Query("""
            select o.id, o.uid from RentOrder o
            where (select sum(i.qty) from RentOrderItem i where i.rentOrder = o)
                > coalesce((select sum(g.qty) from GoodsOutwardItem g where g.rentOrderItem.rentOrder = o), 0)
            order by o.id""")
    List<Object[]> findIdsWithSomethingToSend();

    /**
     * Id and uid of every order with material still out with the customer - more sent on challans
     * than has come back - oldest first. Nothing else is loaded: this feeds a dropdown. Rows are [id, uid].
     */
    @Query("""
            select o.id, o.uid from RentOrder o
            where coalesce((select sum(g.qty) from GoodsOutwardItem g where g.rentOrderItem.rentOrder = o), 0)
                > coalesce((select sum(r.qty) from GoodsInwardItem r where r.rentOrderItem.rentOrder = o), 0)
            order by o.id""")
    List<Object[]> findIdsWithMaterialOut();

    /**
     * Locks the order row until the transaction ends, so two challans for the same order are made
     * one after the other and the second sees what the first sent.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from RentOrder o where o.id = :id")
    Optional<RentOrder> lockById(@Param("id") Long id);
}
