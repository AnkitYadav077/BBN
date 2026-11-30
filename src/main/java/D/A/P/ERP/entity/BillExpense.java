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

/**
 * One "other expense" on a bill, e.g. transport or loading. A bill has none, one or many; they
 * are added to the total after GST.
 */
@Entity
@Table(name = "bill_expense")
@Getter
@Setter
@NoArgsConstructor
public class BillExpense extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bill_id", nullable = false)
    private Bill bill;

    @Column(nullable = false, length = 150)
    private String expenseName;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    // the order they were entered in
    @Column(nullable = false)
    private Integer lineOrder;
}
