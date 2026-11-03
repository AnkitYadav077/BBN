package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import D.A.P.ERP.enums.SupplierLocality;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Who material is bought from: the supplier's name and code, what they supply, where they are,
 * who to speak to, and where to pay them.
 * <p>
 * <strong>Every field is optional.</strong> A vendor is often entered as a name and filled in as
 * the paperwork arrives, so nothing is forced up front - a row with nothing on it will save.
 * <p>
 * The four that identify a supplier - the code, the name, the GST number and the PAN - are
 * unique all the same. Left empty they do not clash, because the database counts two empties as
 * different; filled in, a second row cannot repeat one. That is what stops the same supplier
 * being entered twice under two rows.
 */
@Entity
@Table(name = "vendor_master")
@Getter
@Setter
@NoArgsConstructor
public class VendorMaster extends BaseEntity {

    // stored as typed but trimmed; two rows cannot differ only by case
    @Column(unique = true, length = 150)
    private String supplierName;

    @Column(unique = true, length = 50)
    private String code;

    // what they supply; optional, like everything else here
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vendor_type_id")
    private VendorTypeMaster vendorType;

    /**
     * Whether this is a unit of our own or a third party. Stored as the word rather than a
     * number so the table reads on its own.
     */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private SupplierLocality supplierLocality;

    @Column(unique = true, length = 50)
    private String gstNumber;

    @Column(unique = true, length = 20)
    private String panNumber;

    // false hides the row from the lists people pick from, without deleting it
    @Column(nullable = false)
    private boolean status = true;

    @Column(length = 500)
    private String addressLine1;

    @Column(length = 500)
    private String addressLine2;

    @Column(length = 100)
    private String city;

    // exactly six digits when given; the request checks it before it reaches here
    @Column(length = 6)
    private String pinCode;

    @Column(length = 100)
    private String state;

    @Column(length = 100)
    private String contactPerson;

    @Column(length = 20)
    private String mobile;

    @Column(length = 128)
    private String email;

    @Column(length = 20)
    private String ifsc;

    @Column(name = "account_no", length = 50)
    private String accountNo;

    @Column(length = 150)
    private String bankName;

    @Column(length = 150)
    private String branch;

    // how many days after a bill the supplier is paid
    @Column
    private Integer paymentTermsDays;
}
