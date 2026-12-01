package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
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
 * One delivery challan: goods sent out against an approved rent order. Sending moves the quantity
 * from reserved to in use on the stock.
 * <p>
 * The challan number is {@link #CHALLAN_PREFIX} plus the id, e.g. OUT-1, written onto the row in the
 * same transaction as the insert and kept unique by the database.
 */
@Entity
@Table(name = "goods_outward")
@Getter
@Setter
@NoArgsConstructor
public class GoodsOutward extends BaseEntity {

    public static final String CHALLAN_PREFIX = "OUT-";

    // null only for the moment between the insert and the number being written
    @Column(unique = true, length = 30)
    private String challanNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rent_order_id", nullable = false)
    private RentOrder rentOrder;

    @Column(nullable = false)
    private LocalDate challanDate;

    @Column(length = 20)
    private String vehicleNo;

    @Column(length = 500)
    private String remarks;

    @OneToMany(mappedBy = "goodsOutward", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<GoodsOutwardItem> items = new ArrayList<>();

    public void addItem(GoodsOutwardItem item) {
        item.setGoodsOutward(this);
        items.add(item);
    }

    public BigDecimal getTotalQty() {
        return items.stream().map(GoodsOutwardItem::getQty).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
