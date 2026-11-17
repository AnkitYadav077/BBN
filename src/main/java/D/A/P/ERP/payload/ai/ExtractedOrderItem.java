package D.A.P.ERP.payload.ai;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

/**
 * One line of an order, as the buyer wrote it.
 * <p>
 * Nothing here is a link to a master. The item is described the way the order describes it, and
 * finding the SKU that means is done afterwards, in Java, by searching the SKU master - a model
 * asked to produce a uid would produce one that looks right and does not exist.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ExtractedOrderItem(

        /** The buyer's code for the item, if their order carries one. */
        String itemCode,

        /** What the item is called: "Cotton Rug 4x6", "Polyester Fabric". */
        String itemName,

        /** As written - "4x6 FT", "120x180 CM". Not converted. */
        String size,

        String colour,

        /** The unit the quantity is in: PCS, MTR, KG. Kept apart from the number. */
        String unit,

        /** The number alone, with no unit in it. */
        BigDecimal qty,

        /** Price per unit, never worked out from a total. */
        BigDecimal rate,

        String remarks,

        /**
         * The line of the document this was read from, quoted as it stands.
         * <p>
         * It is what lets someone check the extraction without opening the PDF, and it is the
         * difference between "the quantity is wrong" and "the quantity was read wrong" - two
         * problems with two different fixes.
         */
        String evidence,

        /** How sure the reading was about each field of this line, 0 to 100. */
        Map<String, Integer> confidence
) {

    /** The score for one field of this line, or null when the reading did not give one. */
    public Integer confidenceOf(String field) {
        return confidence == null ? null : confidence.get(field);
    }
}
