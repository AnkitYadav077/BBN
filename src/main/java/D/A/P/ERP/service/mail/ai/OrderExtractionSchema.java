package D.A.P.ERP.service.mail.ai;

import com.openai.core.JsonValue;
import com.openai.models.ResponseFormatJsonSchema;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The JSON schema the extraction is forced to answer in.
 * <p>
 * It is sent with {@code strict} on, which means the service enforces it rather than asking for
 * it: a reply that is not this shape cannot come back at all. That removes a whole class of
 * failure from the pipeline - no broken JSON, no renamed field, no string where a number should
 * be, and therefore no retry loop and no parser written to be forgiving.
 * <p>
 * Every field is {@code ["<type>", "null"]} and every field is required. Those two together are
 * what makes "the order did not say" expressible: the model has to answer for each field, and
 * null is the honest answer. Leaving a field optional instead would let a missing value and an
 * unanswered one look identical.
 * <p>
 * The descriptions are part of the instruction, not documentation. They are the closest thing
 * the model reads to each field, so the rule that matters most for a field is written on it.
 */
final class OrderExtractionSchema {

    static final String NAME = "sr_order_extraction";

    private OrderExtractionSchema() {
    }

    static ResponseFormatJsonSchema.JsonSchema jsonSchema() {
        return ResponseFormatJsonSchema.JsonSchema.builder()
                .name(NAME)
                .description("An order copied out of a customer's mail or document, in the one "
                        + "shape this ERP creates SR orders from")
                .strict(true)
                .schema(schema())
                .build();
    }

    private static ResponseFormatJsonSchema.JsonSchema.Schema schema() {
        var builder = ResponseFormatJsonSchema.JsonSchema.Schema.builder();
        object(orderProperties()).forEach((key, value) ->
                builder.putAdditionalProperty(key, JsonValue.from(value)));
        return builder.build();
    }

    // package-private so a test can check these names still line up with ExtractedOrder's
    static Map<String, Object> orderProperties() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("buyerName", nullable("string",
                "The buyer or customer exactly as the order names them - the Buyer, Customer, "
                        + "Bill To or Sold To party. Not our own company, which is the one "
                        + "receiving the order."));
        properties.put("buyerOrderNo", nullable("string",
                "The buyer's own order number: Order No, PO No, PO Number, Purchase Order "
                        + "Number, Order Reference. Copy it exactly, punctuation included."));
        properties.put("currency", nullable("string",
                "The currency the rates are in, as written: USD, INR, EUR. Null if the order "
                        + "never says. Do not infer it from the country or from a symbol you "
                        + "are unsure of."));
        properties.put("orderDate", nullable("string",
                "The date the order was raised, as yyyy-MM-dd. If the written date could be "
                        + "read two ways - 03/04/2026 being either 3 April or 4 March - return "
                        + "null and say so in conflicts. Never guess which way round it is."));
        properties.put("deliveryBy", nullable("string",
                "The date the goods are wanted by, as yyyy-MM-dd: Delivery Date, Required "
                        + "Delivery, Ship By, Delivery Deadline. Same rule for ambiguous dates."));
        properties.put("exFactory", nullable("string",
                "The date the goods have to be ready to leave the factory, as yyyy-MM-dd. "
                        + "Orders label it in many ways and often do not use the words "
                        + "\"ex-factory\" at all: Ex-Factory, EXF, Ready Date, Ship Not Before, "
                        + "Ship Window From, DLV NOT BEFORE. "
                        + "What identifies it whatever it is called is where it sits: it is "
                        + "after the order date and before the delivery date. So when an order "
                        + "carries a third date between those two, that third date is this "
                        + "field. Null when the order gives only an order date and a delivery "
                        + "date."));
        properties.put("merchandiserName", nullable("string",
                "Almost always null. Only fill this in if the order names a merchandiser at our "
                        + "company by name."));
        properties.put("marketingHeadName", nullable("string", "Almost always null."));
        properties.put("productHeadName", nullable("string", "Almost always null."));
        properties.put("items", Map.of(
                "type", "array",
                "description", "Every line of the order, in the order they are written. Do not "
                        + "leave any out, do not merge two lines that share an item name, and do "
                        + "not add a line for a total or a subtotal.",
                "items", object(itemProperties())));
        properties.put("conflicts", Map.of(
                "type", "array",
                "description", "One entry for each thing the order says twice and differently, "
                        + "or says in a way that could be read two ways: a total that does not "
                        + "match the lines, a date in the mail body disagreeing with the one in "
                        + "the attachment, a quantity written unclearly. Report them here; do "
                        + "not pick a winner.",
                "items", Map.of("type", "string")));
        properties.put("notes", nullable("string",
                "Anything else the person approving this order ought to know. Null if there is "
                        + "nothing."));
        properties.put("confidence", confidence(ConfidenceFields.ORDER,
                "How sure you are about each of the order's own fields."));
        return properties;
    }

    static Map<String, Object> itemProperties() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("itemCode", nullable("string",
                "The buyer's code or design number for this item, if their order carries one. "
                        + "Copy it exactly. Null if the line only has a description."));
        properties.put("itemName", nullable("string",
                "What the item is called or described as, as written."));
        properties.put("size", nullable("string",
                "The size as written - 4x6 FT, 120x180 CM. Do not convert between units."));
        properties.put("colour", nullable("string", "The colour as written."));
        properties.put("unit", nullable("string",
                "The unit the quantity is counted in: PCS, MTR, KG, SQFT. Null if the order "
                        + "does not say. Never put the unit in the qty field."));
        properties.put("qty", nullable("number",
                "How many, as a plain number with no unit in it. \"500 Meters\" is 500 here and "
                        + "MTR in unit. Null if the line does not give a quantity - never carry "
                        + "one down from the line above and never work one out from a total."));
        properties.put("rate", nullable("number",
                "The price for one unit, exactly as the order states it. Null if the order gives "
                        + "no rate. Never divide a total by the quantity to produce one."));
        properties.put("remarks", nullable("string",
                "Anything written against this line - a packing note, a finish, a delivery "
                        + "instruction."));
        properties.put("evidence", nullable("string",
                "The text of the document this line was read from, quoted as it stands, so a "
                        + "person can check the line without opening the file."));
        properties.put("confidence", confidence(ConfidenceFields.ITEM,
                "How sure you are about each field of this line."));
        return properties;
    }

    /**
     * A score out of a hundred for each of {@code fields}, every one of them required.
     * <p>
     * It is a separate object rather than a second half of each field, because wrapping every
     * value in {@code {value, confidence\}} would change the shape the rest of the pipeline
     * reads and buy nothing: the names here are the names there, and a test holds the two
     * together.
     * <p>
     * The scores are not nullable. "I am not sure how sure I am" is not a useful answer, and
     * leaving it possible invites it - whereas a low number is exactly the answer wanted when
     * the text was hard to read.
     */
    private static Map<String, Object> confidence(List<String> fields, String description) {
        Map<String, Object> properties = new LinkedHashMap<>();
        for (String field : fields) {
            properties.put(field, Map.of(
                    "type", "integer",
                    "description", "0 to 100: how sure you are that " + field + " is what the "
                            + "document says."));
        }
        Map<String, Object> object = object(properties);
        object.put("description", description);
        return object;
    }

    /**
     * An object where every property is required and nothing else may be added - what the strict
     * mode insists on, and what stops a field quietly going missing.
     */
    private static Map<String, Object> object(Map<String, Object> properties) {
        Map<String, Object> object = new LinkedHashMap<>();
        object.put("type", "object");
        object.put("properties", properties);
        object.put("required", List.copyOf(properties.keySet()));
        object.put("additionalProperties", false);
        return object;
    }

    /**
     * A field that must be answered, where "the order does not say" is a real answer.
     */
    private static Map<String, Object> nullable(String type, String description) {
        return Map.of("type", List.of(type, "null"), "description", description);
    }
}
