package D.A.P.ERP.repo;

import D.A.P.ERP.entity.PStageMaster;
import D.A.P.ERP.entity.PlantUnitMaster;
import D.A.P.ERP.entity.ProductionOrder;
import D.A.P.ERP.entity.ProductionOrderItem;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.VendorMaster;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ProductionOrderRepository extends JpaRepository<ProductionOrder, Long> {

    // one list only: items is the bag, so the rest are plain links fetched alongside it. The
    // materials hanging off each line are a second list and cannot be joined here; they load on
    // their own, batched 50 at a time by the @BatchSize on the field.
    @EntityGraph(attributePaths = {"vendor", "pstage", "purchaseConcern", "deliverTo", "items",
            "items.srOrder", "items.srOrder.buyer", "items.sku", "items.sku.colour",
            "items.sku.size", "items.sku.image"})
    Optional<ProductionOrder> findByUid(String uid);

    @EntityGraph(attributePaths = {"vendor", "pstage", "purchaseConcern", "deliverTo", "items",
            "items.srOrder", "items.srOrder.buyer", "items.sku", "items.sku.colour",
            "items.sku.size", "items.sku.image"})
    @Override
    List<ProductionOrder> findAll();

    /**
     * Every production order with at least one line for this SR order. One order can in
     * principle cover several SR orders, so it is the lines that are asked rather than the order.
     */
    @EntityGraph(attributePaths = {"vendor", "pstage", "purchaseConcern", "deliverTo", "items",
            "items.srOrder", "items.srOrder.buyer", "items.sku", "items.sku.colour",
            "items.sku.size", "items.sku.image"})
    @Query("""
            select distinct p from ProductionOrder p
            join p.items i
            where i.srOrder.uid = :srOrderUid
            """)
    List<ProductionOrder> findBySrOrderUid(String srOrderUid);

    @EntityGraph(attributePaths = {"vendor", "pstage", "purchaseConcern", "deliverTo", "items",
            "items.srOrder", "items.srOrder.buyer", "items.sku", "items.sku.colour",
            "items.sku.size", "items.sku.image"})
    List<ProductionOrder> findByApproved(boolean approved);

    /**
     * The largest count used by any production order number so far, or nothing when none has
     * been generated yet.
     * <p>
     * Across every year, not within one: the count never starts again, so a count used once is
     * never used again whatever year it is. It is read from the tenth character to the end
     * rather than for a fixed six, because it grows a digit when it passes 999999 and must still
     * be read whole after that.
     * <p>
     * The {@code like} keeps out anything not in the generated shape, and the count is its own -
     * a production order never takes a number from the purchase order series or the other way
     * round.
     */
    @Query("""
            select max(cast(substring(p.poNo, 10) as long)) from ProductionOrder p
            where p.poNo like 'PPO/____/%'
            """)
    Optional<Long> highestPoCount();

    /**
     * Every line already given out against one SR order, whatever vendor it went to, at whatever
     * stage, and whether or not it has been approved.
     * <p>
     * This is what "given" on the production screen adds up, and what the balance is taken from.
     * Pending orders count: pieces already committed to a vendor are not available to commit
     * again, or the same work would be given out twice before anyone approved either order.
     * Deleting the order is what gives them back.
     */
    @Query("""
            select i from ProductionOrderItem i
            left join fetch i.productionOrder po
            left join fetch po.vendor
            left join fetch po.pstage
            left join fetch i.sku
            where i.srOrder.uid = :srOrderUid
            """)
    List<ProductionOrderItem> findLinesBySrOrder(String srOrderUid);

    /**
     * The SR order row, locked until the transaction ends.
     * <p>
     * Cutting a production order reads what is left of a stage and then writes against it. Two
     * of those running at once would both read the same balance and both pass the check, so
     * between them they could give out more pieces than were ordered. Taking this lock first
     * makes them queue, per SR order, which is the only place the race can happen.
     * <p>
     * It is the same row a purchase order locks, which is deliberate: the two screens never
     * contend for the same balance, but locking the one row keeps either from having to know
     * about the other.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o.id from SROrder o where o.uid = :srOrderUid")
    Optional<Long> lockSrOrder(String srOrderUid);

    /**
     * Whether any production order is on this vendor, goes to this unit, is for this stage, or
     * covers this SKU. The masters ask before letting one of their rows be deleted.
     */
    boolean existsByVendor(VendorMaster vendor);

    boolean existsByDeliverTo(PlantUnitMaster deliverTo);

    boolean existsByPstage(PStageMaster pstage);

    @Query("select count(i) > 0 from ProductionOrderItem i where i.sku = :sku")
    boolean existsBySku(SKUMaster sku);
}
