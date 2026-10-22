package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "buyer_master")
@Getter
@Setter
@NoArgsConstructor
public class BuyerMaster extends BaseEntity {

    @Column(nullable = false, length = 150)
    private String buyerName;

    @Column(nullable = false, unique = true, length = 50)
    private String buyerCode;

    @Column(length = 500)
    private String address;

    @Column(length = 100)
    private String city;

    @Column(nullable = false, length = 100)
    private String country;

    @Column(length = 100)
    private String contactPerson;

    @Column(length = 128)
    private String email;

    @Column(length = 150)
    private String buyingHouse;

    @Column(length = 150)
    private String bankName;

    @Column(length = 500)
    private String bankAddress;

    @Column(length = 100)
    private String paymentTerm;

    @Column(length = 100)
    private String ecgc;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "currency_id", nullable = false)
    private CurrencyMaster currency;
}
