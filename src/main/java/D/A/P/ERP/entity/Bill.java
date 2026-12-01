package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import D.A.P.ERP.enums.DiscountType;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * One rent bill: what a customer owes for the goods they held on one rent order over one billing
 * period.
 * <p>
 * Everything printed on the bill is kept here and in {@link BillLine} as it was on the day it was
 * made - the customer's name and address, every hiring row, every amount - so a bill reads the
 * same however the masters, the order or its rates change afterwards.
 * <p>
 * An order's bills run on day after day from the order date, with no gap and no day billed twice,
 * and never past today: {@code BillService} checks this with the order row locked, so two people
 * cannot both bill the same days.
 * <p>
 * The amounts:
 * <pre>
 *   rental charges  = sum of the hiring rows
 *   discount amount = discount value % of the rental charges, or discount value rupees
 *   taxable amount  = rental charges - discount amount
 *   GST amount      = GST % of the taxable amount
 *   bill total      = taxable amount + GST amount + other expenses
 * </pre>
 */
@Entity
@Table(name = "bill", indexes = {
        // "this order's bills" - the overlap check, the last billed day and the register's filter
        @Index(name = "idx_bill_order_period", columnList = "rent_order_id, period_from")
})
@Getter
@Setter
@NoArgsConstructor
public class Bill extends BaseEntity {

    public static final String BILL_PREFIX = "BL-";

    // null only for the moment between the insert and the number being written
    @Column(unique = true, length = 30)
    private String billNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rent_order_id", nullable = false)
    private RentOrder rentOrder;

    // who was billed: the order's customer on the day the bill was made
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private CustomerMaster customer;

    // the "billed to" block, copied from the customer master when the bill was made
    @Column(nullable = false, length = 150)
    private String customerName;

    @Column(length = 500)
    private String billingAddress;

    @Column(length = 100)
    private String billingCity;

    @Column(length = 100)
    private String billingState;

    @Column(length = 6)
    private String billingPin;

    @Column(length = 15)
    private String billingGstin;

    @Column(length = 10)
    private String phone;

    @Column(length = 128)
    private String email;

    // the billing period, both days included
    @Column(nullable = false)
    private LocalDate periodFrom;

    @Column(nullable = false)
    private LocalDate periodTo;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal rentalCharges;

    // null when no discount was given
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private DiscountType discountType;

    // what was typed: 7 for 7%, or 500 for Rs 500
    @Column(precision = 14, scale = 2)
    private BigDecimal discountValue;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal discountAmount;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal taxableAmount;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal gstPercent;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal gstAmount;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal otherExpensesTotal;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal billTotal;

    @OneToMany(mappedBy = "bill", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lineOrder")
    private List<BillLine> lines = new ArrayList<>();

    @OneToMany(mappedBy = "bill", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lineOrder")
    private List<BillExpense> expenses = new ArrayList<>();

    public void addLine(BillLine line) {
        line.setBill(this);
        lines.add(line);
    }

    public void addExpense(BillExpense expense) {
        expense.setBill(this);
        expenses.add(expense);
    }
}
