package D.A.P.ERP.repo;

import D.A.P.ERP.entity.GoodsOutward;
import D.A.P.ERP.entity.RentOrder;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GoodsOutwardRepository extends JpaRepository<GoodsOutward, Long> {

    // the order, its customer, who made it, and every line with its item, size and order line are
    // in the response - one query
    @EntityGraph(attributePaths = {"rentOrder", "rentOrder.customer", "createdBy", "items", "items.item",
            "items.item.size", "items.rentOrderItem"})
    Optional<GoodsOutward> findByUid(String uid);

    @EntityGraph(attributePaths = {"rentOrder", "rentOrder.customer", "createdBy", "items", "items.item",
            "items.item.size", "items.rentOrderItem"})
    Optional<GoodsOutward> findByChallanNoIgnoreCase(String challanNo);

    @EntityGraph(attributePaths = {"rentOrder", "rentOrder.customer", "createdBy", "items", "items.item",
            "items.item.size", "items.rentOrderItem"})
    List<GoodsOutward> findAllByOrderByIdDesc();

    @EntityGraph(attributePaths = {"rentOrder", "rentOrder.customer", "createdBy", "items", "items.item",
            "items.item.size", "items.rentOrderItem"})
    List<GoodsOutward> findByRentOrderOrderByIdDesc(RentOrder rentOrder);

    boolean existsByRentOrder(RentOrder rentOrder);
}
