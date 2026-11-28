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
 * One line of a {@link RentOrderRequest}.
 */
@Entity
@Table(name = "rent_order_request_item")
@Getter
@Setter
@NoArgsConstructor
public class RentOrderRequestItem extends RentLineFields {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "request_id", nullable = false)
    private RentOrderRequest request;

    // on an edit, the approved line this one changes; empty for a line being added. Approving
    // rewrites that line in place, so it keeps its uid; approved lines no request line points at
    // are removed
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rent_order_item_id")
    private RentOrderItem rentOrderItem;
}
