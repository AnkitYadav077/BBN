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
 * How much of one rent order line came back on a return challan.
 */
@Entity
@Table(name = "goods_inward_item")
@Getter
@Setter
@NoArgsConstructor
public class GoodsInwardItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "goods_inward_id", nullable = false)
    private GoodsInward goodsInward;

    // the order line it came back against
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rent_order_item_id", nullable = false)
    private RentOrderItem rentOrderItem;

    // the line's item, kept here too so stock can add up what came back per item in one query
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private ItemMaster item;

    // "return qty"
    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal qty;
}
