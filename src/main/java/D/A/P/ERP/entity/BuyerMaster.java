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

import java.math.BigDecimal;

@Entity
@Table(name = "buyer_master")
@Getter
@Setter
@NoArgsConstructor
public class BuyerMaster extends BaseEntity {

    // two buyers cannot share a name, ignoring case
    @Column(nullable = false, unique = true, length = 150)
    private String buyerName;

    /**
     * Optional. Buyers are often entered from an email before anyone has given them a code, so
     * one can be saved without it and coded later.
     * <p>
     * Still unique where it is filled in: the database counts two empties as different, so any
     * number of buyers may be waiting for a code, but no two may share one.
     */
    @Column(unique = true, length = 50)
    private String buyerCode;

    @Column(length = 500)
    private String address;

    @Column(length = 100)
    private String city;

    @Column(length = 100)
    private String state;

    @Column(length = 20)
    private String postalCode;

    @Column(nullable = false, length = 100)
    private String country;

    // where the goods go, when that is not the main address
    @Column(length = 500)
    private String deliveryAddress;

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

    // GST number in India, VAT number elsewhere
    @Column(length = 50)
    private String gstVatNo;

    // how much the buyer may owe at once, in the buyer's currency
    @Column(precision = 18, scale = 2)
    private BigDecimal creditLimit;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "currency_id", nullable = false)
    private CurrencyMaster currency;
}
