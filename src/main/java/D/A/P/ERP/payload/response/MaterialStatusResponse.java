package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One material an order needs, beside one purchase order that has been cut for it.
 * <p>
 * There is a row per purchase order, not per material: 180 Kg bought from four vendors is four
 * rows, each naming its own order and what was bought on it, and all four repeating the material
 * and the quantity required. A material nothing has been ordered for yet gets one row with no
 * order on it.
 * <p>
 * {@code orderBalance} is what is left to order of the material as a whole, so it reads the same
 * on each of its rows - it answers "how much more to buy", not "how much after this one".
 * <p>
 * {@code subItemType} says whether a sub item was job worked or bought on that order, and is
 * null for yarn and accessories, where the question does not arise. One order that bought the
 * same sub item both ways gives a row for each: those are two different things being bought,
 * and lumping them would lose the one fact this field is here to show.
 * <p>
 * Two dates, because they answer different questions. {@code poDate} is the date written on the
 * order, which is what the paperwork goes by and which nobody has to fill in.
 * {@code poCreatedDate} is when the order was actually cut here, and is always there - use it
 * when the first is empty.
 */
public record MaterialStatusResponse(
        String material,
        String materialUid,
        String materialType,
        String colour,
        String unit,
        BigDecimal reqdQty,
        String poNo,
        String vendor,
        String vendorUid,
        String subItemType,
        LocalDate poDate,
        LocalDateTime poCreatedDate,
        boolean poApproved,
        BigDecimal orderQty,
        BigDecimal orderBalance
) {
}
