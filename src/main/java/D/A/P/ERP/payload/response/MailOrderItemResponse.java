package D.A.P.ERP.payload.response;

import java.math.BigDecimal;

/**
 * One line of an order read out of a mail, shown with both sides of it: what the buyer wrote,
 * and which SKU we matched it to.
 * <p>
 * Both are here so a wrong match is visible. With only the SKU there would be nothing on the
 * screen to compare it against.
 */
public record MailOrderItemResponse(
        Long id,
        String uid,
        Integer lineOrder,

        // what the mail said, untouched
        String itemCode,
        String itemName,
        String size,
        String colour,
        String unit,

        // what it was matched to; null when nothing matched and approving will create a SKU
        String sku,
        String skuUid,
        String styleName,
        String imageUrl,
        boolean skuAutoCreated,

        /**
         * Who is responsible for producing this SKU, or null while nobody has said. The reading
         * never fills it in - a buyer's order does not name our staff.
         */
        String prodHead,
        String prodHeadUid,

        BigDecimal qty,
        BigDecimal rate,
        String remarks,

        /** The text this line was read from, so it can be checked without opening the file. */
        String evidence
) {
}
