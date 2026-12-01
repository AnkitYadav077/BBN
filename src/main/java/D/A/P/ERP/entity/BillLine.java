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
import java.time.LocalDate;

/**
 * One hiring row of a bill: a quantity of one order line that went out on one challan and stayed
 * with the customer from one day to another inside the billing period.
 * <p>
 * A row ends either on the day the goods came back - then it names the return challan, says
 * "Returned IN-n" and carries the return qty - or on the last day of the period, when they are
 * still out. Rows of one order line share a {@code srNo} and are printed together under it.
 * <p>
 * The links say where a row came from; the copied names, dates and amounts are what was billed,
 * and do not change when the masters or the order do.
 */
@Entity
@Table(name = "bill_line")
@Getter
@Setter
@NoArgsConstructor
public class BillLine extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bill_id", nullable = false)
    private Bill bill;

    // the bill's "Sr. no.": one per order line, shared by all its rows
    @Column(nullable = false)
    private Integer srNo;

    // the printed order of the rows, across the whole bill
    @Column(nullable = false)
    private Integer lineOrder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rent_order_item_id", nullable = false)
    private RentOrderItem rentOrderItem;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private ItemMaster item;

    // "Material description"
    @Column(nullable = false, length = 150)
    private String itemName;

    // "UOM"; null when the item has no unit
    @Column(length = 50)
    private String unitName;

    // the order line's rent for one piece for one day
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal rate;

    // the challan the goods went out on
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "goods_outward_id", nullable = false)
    private GoodsOutward goodsOutward;

    @Column(nullable = false, length = 30)
    private String challanNo;

    @Column(nullable = false)
    private LocalDate challanDate;

    // how much was with the customer from fromDate to toDate
    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal qty;

    @Column(nullable = false)
    private LocalDate fromDate;

    @Column(nullable = false)
    private LocalDate toDate;

    // toDate - fromDate + 1: the day it went out and the day it came back both count
    @Column(nullable = false)
    private Integer hiringDays;

    // qty x rate
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal perDayRent;

    // perDayRent x hiringDays
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal rentalCharges;

    // the return challan that ended this row; null while the goods are still out
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "goods_inward_id")
    private GoodsInward goodsInward;

    // "Returned IN-1"; empty on a row whose goods are still out
    @Column(length = 100)
    private String remarks;

    @Column(precision = 12, scale = 3)
    private BigDecimal returnQty;
}
