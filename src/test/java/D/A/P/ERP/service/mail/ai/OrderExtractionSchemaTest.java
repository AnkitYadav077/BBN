package D.A.P.ERP.service.mail.ai;

import D.A.P.ERP.payload.ai.ExtractedOrder;
import D.A.P.ERP.payload.ai.ExtractedOrderItem;
import D.A.P.ERP.utils.MailOrderJson;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Keeps the shape we ask for and the shape we read in step.
 * <p>
 * The schema is sent to the service and the record is what the reply is parsed into, and nothing
 * connects the two but a matching set of names. Add a field to the record and forget the schema
 * and it is null for ever; add it to the schema and forget the record and it is quietly thrown
 * away. Neither fails, neither logs, and both produce orders missing something. This test is the
 * only thing standing between those two files.
 */
class OrderExtractionSchemaTest {

    @Test
    void asksForEveryFieldTheOrderRecordHolds() {
        assertThat(OrderExtractionSchema.orderProperties().keySet())
                .containsExactlyInAnyOrderElementsOf(componentsOf(ExtractedOrder.class));
    }

    @Test
    void asksForEveryFieldALineHolds() {
        assertThat(OrderExtractionSchema.itemProperties().keySet())
                .containsExactlyInAnyOrderElementsOf(componentsOf(ExtractedOrderItem.class));
    }

    @Test
    void makesEveryFieldAnswerable() {
        // The service enforces the schema, so a field left out of "required" could simply be
        // missing from the reply - and a missing field and an unanswered one would look the
        // same. Every field required, every one nullable, is what makes "the order did not say"
        // a thing the model can actually tell us.
        Map<String, Object> order = OrderExtractionSchema.orderProperties();

        for (Map.Entry<String, Object> entry : order.entrySet()) {
            @SuppressWarnings("unchecked")
            Map<String, Object> field = (Map<String, Object>) entry.getValue();
            Object type = field.get("type");
            if (type instanceof List<?> union) {
                assertThat(new java.util.ArrayList<Object>(union))
                        .as("%s must allow null", entry.getKey()).contains("null");
            } else {
                // items and conflicts are arrays, which are empty rather than null when there
                // is nothing in them
                assertThat(type).as("%s", entry.getKey()).isEqualTo("array");
            }
        }
    }

    @Test
    void refusesAnythingNotInTheSchema() {
        var jsonSchema = OrderExtractionSchema.jsonSchema();

        assertThat(jsonSchema.name()).isEqualTo(OrderExtractionSchema.NAME);
        // strict is the whole reason there is no malformed-JSON branch in the extraction service
        assertThat(jsonSchema.strict()).contains(true);
    }

    @Test
    void readsBackAReplyOfTheShapeItAsksFor() {
        // what a well-formed answer looks like, including the nulls that say "the order did not
        // say" rather than leaving the field out
        String reply = """
                {
                  "buyerName": "ABC Textile",
                  "buyerOrderNo": "PO-2026-101",
                  "currency": "USD",
                  "orderDate": null,
                  "deliveryBy": "2026-12-25",
                  "exFactory": null,
                  "merchandiserName": null,
                  "marketingHeadName": null,
                  "productHeadName": null,
                  "items": [
                    {
                      "itemCode": "ABC-101",
                      "itemName": "Cotton Rug 4x6",
                      "size": "4x6 FT",
                      "colour": "Natural",
                      "unit": "PCS",
                      "qty": 500,
                      "rate": 12.5,
                      "remarks": null,
                      "evidence": "ABC-101 Cotton Rug 4x6 Natural 500 PCS @ 12.50"
                    }
                  ],
                  "conflicts": [],
                  "notes": null
                }
                """;

        ExtractedOrder order = read(reply);

        assertThat(order.buyerName()).isEqualTo("ABC Textile");
        assertThat(order.orderDate()).isNull();
        assertThat(order.itemsOrEmpty()).hasSize(1);
        assertThat(order.itemsOrEmpty().getFirst().qty()).isEqualByComparingTo("500");
        // a rate with decimals has to survive as a decimal, not become a double
        assertThat(order.itemsOrEmpty().getFirst().rate()).isEqualByComparingTo("12.5");
        assertThat(order.conflictsOrEmpty()).isEmpty();
    }

    @Test
    void survivesAFieldItHasNeverHeardOf() {
        // the schema is enforced, so this should not happen - but a field added to the schema
        // ahead of the record must not take a running app down with it
        ExtractedOrder order = read("""
                {"buyerName": "ABC", "somethingNew": "x", "items": [], "conflicts": []}
                """);

        assertThat(order.buyerName()).isEqualTo("ABC");
    }

    private static ExtractedOrder read(String json) {
        try {
            return MailOrderJson.mapper().readValue(json, ExtractedOrder.class);
        } catch (Exception e) {
            throw new IllegalStateException("Could not read the test reply", e);
        }
    }

    private static List<String> componentsOf(Class<?> record) {
        return Arrays.stream(record.getRecordComponents())
                .map(RecordComponent::getName)
                .toList();
    }
}
