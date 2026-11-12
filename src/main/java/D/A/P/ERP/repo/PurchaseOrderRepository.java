package D.A.P.ERP.repo;

import D.A.P.ERP.entity.PlantUnitMaster;
import D.A.P.ERP.entity.PurchaseOrder;
import D.A.P.ERP.entity.PurchaseOrderItem;
import D.A.P.ERP.entity.VendorMaster;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {

    // one list only: items is the bag, so the rest are plain links fetched alongside it
    @EntityGraph(attributePaths = {"vendor", "purchaseConcern", "deliverTo", "items",
            "items.srOrder", "items.srOrder.buyer", "items.yarn", "items.subItem",
            "items.accessories", "items.pstage"})
    Optional<PurchaseOrder> findByUid(String uid);

    @EntityGraph(attributePaths = {"vendor", "purchaseConcern", "deliverTo", "items",
            "items.srOrder", "items.srOrder.buyer", "items.yarn", "items.subItem",
            "items.accessories", "items.pstage"})
    @Override
    List<PurchaseOrder> findAll();

    /**
     * Every purchase order with at least one line buying for this SR order. One order can cover
     * several SR orders, so it is the lines that are asked rather than the order.
     */
    @EntityGraph(attributePaths = {"vendor", "purchaseConcern", "deliverTo", "items",
            "items.srOrder", "items.srOrder.buyer", "items.yarn", "items.subItem",
            "items.accessories", "items.pstage"})
    @Query("""
            select distinct p from PurchaseOrder p
            join p.items i
            where i.srOrder.uid = :srOrderUid
            """)
    List<PurchaseOrder> findBySrOrderUid(String srOrderUid);

    @EntityGraph(attributePaths = {"vendor", "purchaseConcern", "deliverTo", "items",
            "items.srOrder", "items.srOrder.buyer", "items.yarn", "items.subItem",
            "items.accessories", "items.pstage"})
    List<PurchaseOrder> findByApproved(boolean approved);

    /**
     * The largest count used by any purchase order number so far, or nothing when none has been
     * generated yet.
     * <p>
     * Across every year, not within one: the count never starts again, so a count used once is
     * never used again whatever year it is.
     * <p>
     * The count is read from the ninth character to the end rather than for a fixed six, because
     * it grows a digit when it passes 999999 and must still be read whole after that.
     * <p>
     * The {@code like} keeps out anything not in the generated shape - an order saved before the
     * numbers were generated carries whatever was typed, and the end of it is not a count.
     */
    @Query("""
            select max(cast(substring(p.poNo, 9) as long)) from PurchaseOrder p
            where p.poNo like 'PO/____/%'
            """)
    Optional<Long> highestPoCount();

    /**
     * Every line already ordered against one SR order, whatever vendor it went to and whether or
     * not it has been approved.
     * <p>
     * This is what "ordered" on the requirements screen adds up, and what the balance is taken
     * from. Pending orders count: a quantity already committed to a vendor is not available to
     * commit again, or the same material would be bought twice before anyone approved either
     * order. Deleting the order is what gives the quantity back.
     * <p>
     * The three masters are fetched with the lines because the material's uid comes from
     * whichever one the line points at.
     */
    @Query("""
            select i from PurchaseOrderItem i
            left join fetch i.purchaseOrder po
            left join fetch po.vendor
            left join fetch i.yarn
            left join fetch i.subItem
            left join fetch i.accessories
            where i.srOrder.uid = :srOrderUid
            """)
    List<PurchaseOrderItem> findLinesBySrOrder(String srOrderUid);

    /**
     * The SR order row, locked until the transaction ends.
     * <p>
     * Cutting a purchase order reads what is left of a requirement and then writes against it.
     * Two of those running at once would both read the same balance and both pass the check, so
     * between them they could order more than the requirement. Taking this lock first makes them
     * queue, per SR order, which is the only place the race can happen.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o.id from SROrder o where o.uid = :srOrderUid")
    Optional<Long> lockSrOrder(String srOrderUid);

    /**
     * Whether any purchase order is on this vendor, or goes to this unit. The masters ask before
     * letting one of their rows be deleted.
     */
    boolean existsByVendor(VendorMaster vendor);

    boolean existsByDeliverTo(PlantUnitMaster deliverTo);
}
