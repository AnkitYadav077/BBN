package D.A.P.ERP.service.mail;

import D.A.P.ERP.entity.MailOrder;
import D.A.P.ERP.entity.MailOrderFieldConfidence;
import D.A.P.ERP.entity.MailOrderItem;
import D.A.P.ERP.payload.ai.ExtractedOrder;
import D.A.P.ERP.payload.ai.ExtractedOrderItem;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Which fields of a reading get put in front of a person.
 * <p>
 * The rule is one line - keep what scored under the threshold - and everything that can go wrong
 * with it is at the edges: a score of exactly the threshold, a field the model did not score at
 * all, a null value that was read with doubt, a score outside the scale. Each of those has a
 * wrong answer that is silent, which is why they are tested rather than argued about.
 * <p>
 * No Spring, no mailbox, no model: the rule is a pure function and is tested as one.
 */
class LowConfidenceFieldsTest {

    private static final int THRESHOLD = 95;

    @Test
    void keepsOnlyWhatScoredUnderTheThreshold() {
        MailOrder mail = mail(line(1, "ABC-101", new BigDecimal("500")));

        List<MailOrderFieldConfidence> low = MailOrderIngestService.lowConfidenceOf(
                mail,
                order(Map.of("buyerName", 98, "buyerOrderNo", 60, "currency", 95,
                                "orderDate", 100, "deliveryBy", 94, "exFactory", 100),
                        Map.of("itemCode", 99, "itemName", 99, "size", 99, "colour", 99,
                                "unit", 99, "qty", 71, "rate", 99)),
                THRESHOLD);

        assertThat(low)
                .extracting(MailOrderFieldConfidence::getLineOrder,
                        MailOrderFieldConfidence::getFieldName,
                        MailOrderFieldConfidence::getConfidence)
                .containsExactly(
                        tuple(null, "buyerOrderNo", 60),
                        tuple(null, "deliveryBy", 94),
                        tuple(1, "qty", 71));
    }

    @Test
    void letsThroughAFieldScoredExactlyTheThreshold() {
        // 95 is "at or above", not "under". Getting this backwards would put every merely-good
        // field on the review list and the list would stop being read.
        assertThat(only(Map.of("currency", 95))).isEmpty();
        assertThat(only(Map.of("currency", 94))).hasSize(1);
    }

    @Test
    void leavesAnUnscoredFieldAlone() {
        // no safe default exists: certain would hide it, doubtful would bury the screen
        assertThat(only(Map.of())).isEmpty();
    }

    @Test
    void keepsANullTheReadingWasUnsureOf() {
        MailOrder mail = mail();
        mail.setDeliveryBy(null);

        List<MailOrderFieldConfidence> low = MailOrderIngestService.lowConfidenceOf(
                mail, order(Map.of("deliveryBy", 40), Map.of()), THRESHOLD);

        // "there is no delivery date" and "I could not read the delivery date" look identical on
        // the row; the score is the only thing that tells them apart, so a low-scored null is
        // the most useful row on this list rather than one to drop
        assertThat(low).singleElement().satisfies(field -> {
            assertThat(field.getFieldName()).isEqualTo("deliveryBy");
            assertThat(field.getValueText()).isNull();
            assertThat(field.getConfidence()).isEqualTo(40);
        });
    }

    @Test
    void writesDownTheValueAsItWasRead() {
        MailOrder mail = mail(line(1, "ABC-101", new BigDecimal("500")));

        List<MailOrderFieldConfidence> low = MailOrderIngestService.lowConfidenceOf(
                mail,
                order(Map.of("buyerName", 50), Map.of("qty", 50)),
                THRESHOLD);

        assertThat(low)
                .extracting(MailOrderFieldConfidence::getValueText)
                .containsExactly("Kmart", "500");
    }

    @Test
    void clampsAScoreOutsideTheScale() {
        // the model misreading its own instruction is not a reason to show -3% on a screen
        assertThat(only(Map.of("currency", -3)).getFirst().getConfidence()).isZero();
    }

    @Test
    void scoresEveryLineSeparately() {
        MailOrder mail = mail(line(1, "ABC-101", new BigDecimal("500")),
                line(2, "ABC-102", new BigDecimal("200")));

        ExtractedOrder order = new ExtractedOrder("Kmart", "PO-1", "USD", null, null, null,
                null, null, null,
                List.of(item(Map.of("qty", 99)), item(Map.of("qty", 30))),
                List.of(), null, Map.of());

        List<MailOrderFieldConfidence> low =
                MailOrderIngestService.lowConfidenceOf(mail, order, THRESHOLD);

        // only the second line is in doubt, and the row says which line that is
        assertThat(low).singleElement().satisfies(field -> {
            assertThat(field.getLineOrder()).isEqualTo(2);
            assertThat(field.getFieldName()).isEqualTo("qty");
        });
    }

    @Test
    void survivesAReadingWithFewerLinesThanTheRowsItProduced() {
        // the two lists are walked together; a mismatch must not throw in the middle of ingest.
        // Two rows on the mail, one line in the reading - which cannot happen, and would take
        // the whole ingest down with an index error if it did.
        MailOrder mail = mail(line(1, "ABC-101", new BigDecimal("500")),
                line(2, "ABC-102", new BigDecimal("200")));

        List<MailOrderFieldConfidence> low = MailOrderIngestService.lowConfidenceOf(
                mail, order(Map.of("buyerName", 10), Map.of()), THRESHOLD);

        assertThat(low).extracting(MailOrderFieldConfidence::getFieldName)
                .containsExactly("buyerName");
    }

    // ---------------------------------------------------------------- fixtures

    private static List<MailOrderFieldConfidence> only(Map<String, Integer> orderScores) {
        return MailOrderIngestService.lowConfidenceOf(mail(), order(orderScores, Map.of()),
                THRESHOLD);
    }

    private static MailOrder mail(MailOrderItem... items) {
        MailOrder mail = new MailOrder();
        mail.setBuyerNameText("Kmart");
        mail.setBuyerOrderNo("PO-1");
        mail.setCurrencyText("USD");
        mail.setDeliveryBy(LocalDate.of(2026, 12, 25));
        mail.replaceItems(List.of(items));
        return mail;
    }

    private static MailOrderItem line(int lineOrder, String itemCode, BigDecimal qty) {
        MailOrderItem item = new MailOrderItem();
        item.setLineOrder(lineOrder);
        item.setItemCodeText(itemCode);
        item.setQty(qty);
        return item;
    }

    private static ExtractedOrder order(Map<String, Integer> orderScores,
                                        Map<String, Integer> itemScores) {
        return new ExtractedOrder("Kmart", "PO-1", "USD", null, null, null, null, null, null,
                List.of(item(itemScores)), List.of(), null, orderScores);
    }

    private static ExtractedOrderItem item(Map<String, Integer> scores) {
        return new ExtractedOrderItem("ABC-101", null, null, null, null, new BigDecimal("500"),
                null, null, null, scores);
    }
}
