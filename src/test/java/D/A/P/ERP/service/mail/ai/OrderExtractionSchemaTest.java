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
                // is nothing in them; confidence is an object of scores, every one required and
                // none of them nullable - "I am not sure how sure I am" is not a useful answer
                assertThat(type).as("%s", entry.getKey()).isIn("array", "object");
            }
        }
    }

    @Test
    void scoresFieldsThatActuallyExist() {
        // A score keyed on a name no field has is dropped on the floor by the ingest, silently.
        // It is the same drift the two tests above guard, one level down.
        assertThat(OrderExtractionSchema.orderProperties().keySet())
                .containsAll(ConfidenceFields.ORDER);
        assertThat(OrderExtractionSchema.itemProperties().keySet())
                .containsAll(ConfidenceFields.ITEM);
    }

    @Test
    void asksForAScoreOnEveryFieldItMeansToKeep() {
        assertThat(scoredNames(OrderExtractionSchema.orderProperties()))
                .containsExactlyElementsOf(ConfidenceFields.ORDER);
        assertThat(scoredNames(OrderExtractionSchema.itemProperties()))
                .containsExactlyElementsOf(ConfidenceFields.ITEM);
    }

    @SuppressWarnings("unchecked")
    private static List<String> scoredNames(Map<String, Object> properties) {
        Map<String, Object> confidence = (Map<String, Object>) properties.get("confidence");
        assertThat(confidence).as("the schema must ask for confidence").isNotNull();
        // required and properties have to agree, or a score could simply be left out
        assertThat(confidence.get("required"))
                .isEqualTo(List.copyOf(((Map<String, Object>) confidence.get("properties")).keySet()));
        assertThat(confidence.get("additionalProperties")).isEqualTo(false);
        return List.copyOf(((Map<String, Object>) confidence.get("properties")).keySet());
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
                      "evidence": "ABC-101 Cotton Rug 4x6 Natural 500 PCS @ 12.50",
                      "confidence": {
                        "itemCode": 99, "itemName": 97, "size": 95, "colour": 88,
                        "unit": 99, "qty": 71, "rate": 99
                      }
                    }
                  ],
                  "conflicts": [],
                  "notes": null,
                  "confidence": {
                    "buyerName": 98, "buyerOrderNo": 99, "currency": 96,
                    "orderDate": 100, "deliveryBy": 93, "exFactory": 100
                  }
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
        // a null orderDate scored 100 is the model saying "there is no order date", not "I could
        // not read it" - the two look the same on the row and only the score tells them apart
        assertThat(order.confidenceOf("orderDate")).isEqualTo(100);
        assertThat(order.confidenceOf("deliveryBy")).isEqualTo(93);
        assertThat(order.itemsOrEmpty().getFirst().confidenceOf("qty")).isEqualTo(71);
    }

    @Test
    void treatsAnUnscoredFieldAsUnscoredRatherThanCertain() {
        // there is no safe default: certain would hide the field, doubtful would bury the screen
        ExtractedOrder order = read("""
                {"buyerName": "ABC", "items": [], "conflicts": []}
                """);

        assertThat(order.confidenceOf("buyerName")).isNull();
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
