package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "customer_master")
@Getter
@Setter
@NoArgsConstructor
public class CustomerMaster extends BaseEntity {

    // stored trimmed; two customers cannot differ only by case
    @Column(nullable = false, unique = true, length = 150)
    private String customerName;

    @Column(length = 100)
    private String contactPerson;

    // ten digits, no country code or spaces, e.g. "9876543210"
    @Column(length = 10)
    private String phone;

    @Column(length = 128)
    private String email;

    // where the invoice goes
    @Column(length = 500)
    private String billingAddress;

    @Column(length = 100)
    private String billingCity;

    @Column(length = 100)
    private String billingState;

    // six digit Indian PIN code
    @Column(length = 6)
    private String billingPin;

    // fifteen characters, stored upper case, e.g. "27ABCDE1234F1Z5"
    @Column(length = 15)
    private String billingGstin;

    // where the goods go; can differ from the billing address
    @Column(length = 500)
    private String deliveryAddress;

    @Column(length = 100)
    private String deliveryCity;

    @Column(length = 100)
    private String deliveryState;

    @Column(length = 6)
    private String deliveryPin;

    // switched off rather than deleted once it is in use
    @Column(nullable = false)
    private boolean status = true;
}
