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
 * One line of an SR order as it stood when the order was last approved.
 * <p>
 * Material requirements are worked out from these rows rather than from the live lines, so an
 * edit cannot move what is being bought until an admin has approved it. Changing a quantity from
 * 1200 to 2000 sends the order back for approval and the requirements go on saying 1200 until
 * someone signs the change off.
 * <p>
 * The whole line is copied, so the approved order can be shown complete without reading the live
 * one - which may since have been edited, or removed altogether.
 * <p>
 * What is copied is not the same question as what sends the order back for approval. Four fields
 * do that: the SKU, the quantity, the rate and the BOM type - what is being made, how much of it,
 * for how much, and to which recipe. The rest is copied so a screen has it, but editing a remark
 * or a percentage leaves the approval alone, and this copy then shows the older one until the
 * next approval.
 * <p>
 * {@code itemUid} is the live line this was copied from, kept so a screen can still offer to edit
 * it. A line removed after the last approval leaves its copy behind - that is the point, the order
 * still needs what was approved - and then the uid points at nothing until the order is approved
 * again.
 * <p>
 * There is no API of its own. These rows appear and disappear as orders are approved.
 */
@Entity
@Table(name = "sr_order_approved_item")
@Getter
@Setter
@NoArgsConstructor
public class SROrderApprovedItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sr_order_id", nullable = false)
    private SROrder srOrder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sku_id", nullable = false)
    private SKUMaster sku;

    // the live line this was copied from; it may since have been removed
    @Column(nullable = false, length = 64)
    private String itemUid;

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

    // keeps the lines in the order the order lists them
    @Column(nullable = false)
    private int lineOrder;
}
