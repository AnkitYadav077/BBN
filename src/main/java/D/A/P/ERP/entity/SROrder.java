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

import java.time.LocalDate;

@Entity
@Table(name = "sr_order")
@Getter
@Setter
@NoArgsConstructor
public class SROrder extends BaseEntity {

    /** Put in front of the internal order number in responses, so ION 1 is shown as SR-1. */
    public static final String ION_PREFIX = "SR-";

    /**
     * Internal order number: 1, 2, 3 ... handed out by the service, separate from the database id
     * so it can be renumbered later without touching the primary key.
     */
    @Column(nullable = false, unique = true)
    private Long ion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "buyer_id", nullable = false)
    private BuyerMaster buyer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "currency_id")
    private CurrencyMaster currency;

    // the buyer's own PO number
    @Column(nullable = false, length = 100)
    private String buyerOrderNo;

    private LocalDate orderDate;

    @Column(nullable = false)
    private LocalDate deliveryBy;

    private LocalDate exFactory;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "merchandiser_id")
    private UserMaster merchandiser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "marketing_head_id")
    private UserMaster marketingHead;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_head_id")
    private UserMaster productHead;
}
