package D.A.P.ERP.repo;

import D.A.P.ERP.entity.CustomerMaster;
import D.A.P.ERP.entity.RentOrder;
import D.A.P.ERP.entity.RentOrderRequest;
import D.A.P.ERP.enums.RequestStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RentOrderRequestRepository extends JpaRepository<RentOrderRequest, Long> {

    // everything the response shows, in one query: the customer, the order, who raised and who
    // decided, and every line with its item and the approved line it changes
    @EntityGraph(attributePaths = {"customer", "rentOrder", "createdBy", "decidedBy", "items", "items.item",
            "items.rentOrderItem"})
    Optional<RentOrderRequest> findByUid(String uid);

    // looked up by the number in "RQ-1"
    @EntityGraph(attributePaths = {"customer", "rentOrder", "createdBy", "decidedBy", "items", "items.item",
            "items.rentOrderItem"})
    Optional<RentOrderRequest> findWithItemsById(Long id);

    @EntityGraph(attributePaths = {"customer", "rentOrder", "createdBy", "decidedBy", "items", "items.item",
            "items.rentOrderItem"})
    List<RentOrderRequest> findAllByOrderByIdDesc();

    @EntityGraph(attributePaths = {"customer", "rentOrder", "createdBy", "decidedBy", "items", "items.item",
            "items.rentOrderItem"})
    List<RentOrderRequest> findByStatusOrderByIdDesc(RequestStatus status);

    // one change at a time per order: a second edit waits until the first is decided
    boolean existsByRentOrderAndStatus(RentOrder rentOrder, RequestStatus status);

    boolean existsByCustomer(CustomerMaster customer);

    // when an approved order is deleted, its request history stays but stops pointing at it
    @Modifying
    @Query("update RentOrderRequest r set r.rentOrder = null where r.rentOrder = :order")
    void detachFrom(@Param("order") RentOrder order);
}
