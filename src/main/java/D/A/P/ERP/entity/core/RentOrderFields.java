package D.A.P.ERP.entity.core;

import D.A.P.ERP.entity.CustomerMaster;
import jakarta.persistence.Column;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

/**
 * What a rent order's header holds, shared by the approved order (RentOrder) and the order
 * waiting for approval (RentOrderRequest).
 */
@MappedSuperclass
@Getter
@Setter
public abstract class RentOrderFields extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private CustomerMaster customer;

    // how many days the goods are expected to be out; a line takes this unless it says otherwise
    @Column(nullable = false)
    private Integer estimatedDays;

    @Column(nullable = false)
    private LocalDate orderDate;

    // when the goods came back; empty until they do
    private LocalDate returnDate;

    public void copyHeaderFrom(RentOrderFields other) {
        customer = other.getCustomer();
        estimatedDays = other.getEstimatedDays();
        orderDate = other.getOrderDate();
        returnDate = other.getReturnDate();
    }
}
