package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * One material an SR order still needs, and how much of it is left to order.
 * <p>
 * One row per material, colour and unit, added up across every SKU on the order - the same yarn
 * on two SKUs is one row here, with the two requirements summed and both SKUs named in
 * {@code usedIn}. The same yarn in two colours stays two rows, because they are bought apart.
 * <p>
 * Pass {@code materialUid}, {@code colour} and {@code unit} straight back when cutting the
 * order: together they say which row is being filled.
 */
public record PoRequirementLineResponse(
        String material,
        String materialUid,
        String materialType,
        List<String> usedIn,
        String colour,
        String size,
        String unit,
        BigDecimal required,
        BigDecimal ordered,
        BigDecimal balance,

        /**
         * Whether this material has a BOM of its own that has been approved. Only a sub item
         * ever can; yarn and accessories read false. A sub item reading false cannot be job
         * worked, because nothing says what it is made of.
         */
        boolean bomApproved,

        /**
         * What the sub item is made of, per one of it. Only filled when the call asked for it
         * with {@code withBom=true}, and only for a sub item that has an approved BOM;
         * otherwise empty.
         */
        List<PoRequirementBomLineResponse> bom
) {
}
