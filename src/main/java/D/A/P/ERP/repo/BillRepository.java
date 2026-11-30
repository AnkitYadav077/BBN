package D.A.P.ERP.repo;

import D.A.P.ERP.entity.Bill;
import D.A.P.ERP.entity.RentOrder;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BillRepository extends JpaRepository<Bill, Long> {

    // one bill as it is printed: its order, who made it and every hiring row in one query; the
    // expenses are a second list and come in one more query, as two lists cannot be fetched together
    @EntityGraph(attributePaths = {"rentOrder", "customer", "createdBy", "lines", "lines.item"})
    Optional<Bill> findByUid(String uid);

    @EntityGraph(attributePaths = {"rentOrder", "customer", "createdBy", "lines", "lines.item"})
    Optional<Bill> findByBillNoIgnoreCase(String billNo);

    // the register: the bill row carries everything it shows except the order number and who made it
    @EntityGraph(attributePaths = {"rentOrder", "createdBy"})
    List<Bill> findAllByOrderByIdDesc();

    @EntityGraph(attributePaths = {"rentOrder", "createdBy"})
    List<Bill> findByRentOrderOrderByIdDesc(RentOrder rentOrder);

    /**
     * The order's bills that share at least one day with from..to, earliest first. Empty means
     * the period is free to bill.
     */
    @Query("""
            select b from Bill b
            where b.rentOrder.id = :orderId and b.periodFrom <= :to and b.periodTo >= :from
            order by b.periodFrom""")
    List<Bill> findOverlapping(@Param("orderId") Long orderId, @Param("from") LocalDate from,
                               @Param("to") LocalDate to);

    // the order's bill that reaches furthest, which is where the next one starts
    Optional<Bill> findFirstByRentOrderIdOrderByPeriodToDesc(Long rentOrderId);

    /**
     * The last billed day of every order that has a bill. Rows are [rentOrderId, max periodTo].
     */
    @Query("select b.rentOrder.id, max(b.periodTo) from Bill b group by b.rentOrder.id")
    List<Object[]> lastBilledPerOrder();
}
