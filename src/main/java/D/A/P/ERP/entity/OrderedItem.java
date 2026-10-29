package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import D.A.P.ERP.enums.BomType;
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

import java.math.BigDecimal;

/**
 * One line of an SR order: which SKU, how much of it and at what rate. The SKU brings the
 * unchanging details with it, so only the per order numbers are kept here.
 * <p>
 * There is no API of its own. Lines are created, replaced and deleted through the SR Order APIs.
 */
@Entity
@Table(name = "ordered_item")
@Getter
@Setter
@NoArgsConstructor
public class OrderedItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sr_order_id", nullable = false)
    private SROrder srOrder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sku_id", nullable = false)
    private SKUMaster sku;

    /**
     * Which of the SKU's BOMs this line is made to - one of A to D, never more than one. It is
     * the type and not a link to the BOM row, so deleting a BOM cannot take an order line with
     * it; the type is left pointing at nothing and can be set again.
     * <p>
     * Optional: a line can be taken before anyone has decided which BOM it runs on.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "bom_type", length = 1)
    private BomType bomType;

    @Column(precision = 18, scale = 3)
    private BigDecimal qty;

    @Column(precision = 18, scale = 4)
    private BigDecimal rate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "prod_head_id")
    private UserMaster prodHead;

    @Column(precision = 6, scale = 2)
    private BigDecimal orderPercent;

    @Column(precision = 6, scale = 2)
    private BigDecimal prodPercent;

    @Column(length = 500)
    private String remarks;
}
