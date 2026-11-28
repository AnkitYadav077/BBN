package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.RentLineFields;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One item on an approved {@link RentOrder}. Written only by approving a request.
 */
@Entity
@Table(name = "rent_order_item")
@Getter
@Setter
@NoArgsConstructor
public class RentOrderItem extends RentLineFields {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rent_order_id", nullable = false)
    private RentOrder rentOrder;
}
