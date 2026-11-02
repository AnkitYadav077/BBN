package D.A.P.ERP.utils;

import D.A.P.ERP.entity.OrderedItem;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.SROrder;
import D.A.P.ERP.entity.SROrderApprovedItem;
import D.A.P.ERP.enums.BomType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards what the approved copy of an order holds.
 * <p>
 * It matters that this stays exactly the three things the requirements are worked out from. Copy
 * one more - a rate, say - and editing that field would quietly start sending orders back for
 * approval, because the two lists have to agree on what counts as a change.
 */
class SROrderSnapshotTest {

    @Test
    void copiesTheSkuTheQuantityAndTheBomType() {
        SROrder order = new SROrder();
        order.addItem(line("CUS-4343", BomType.A, "1200", "45.50"));

        List<SROrderApprovedItem> copy = SROrderSnapshot.of(order);

        assertThat(copy).singleElement().satisfies(item -> {
            assertThat(item.getSku().getItemCode()).isEqualTo("CUS-4343");
            assertThat(item.getQty()).isEqualTo(new BigDecimal("1200"));
            assertThat(item.getBomType()).isEqualTo(BomType.A);
            assertThat(item.getLineOrder()).isZero();
        });
    }

    @Test
    void keepsTheLinesInTheOrderTheyWereOn() {
        SROrder order = new SROrder();
        order.addItem(line("CUS-4343", BomType.A, "1200", null));
        order.addItem(line("CUS-4545", BomType.B, "800", null));
        order.addItem(line("CUS-4747", null, "100", null));

        List<SROrderApprovedItem> copy = SROrderSnapshot.of(order);

        assertThat(copy).extracting(item -> item.getSku().getItemCode(),
                        SROrderApprovedItem::getLineOrder)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("CUS-4343", 0),
                        org.assertj.core.groups.Tuple.tuple("CUS-4545", 1),
                        org.assertj.core.groups.Tuple.tuple("CUS-4747", 2));
    }

    @Test
    void copiesALineThatHasNoBomTypeOrQuantity() {
        SROrder order = new SROrder();
        order.addItem(line("CUS-4343", null, null, null));

        List<SROrderApprovedItem> copy = SROrderSnapshot.of(order);

        assertThat(copy).singleElement().satisfies(item -> {
            assertThat(item.getBomType()).isNull();
            assertThat(item.getQty()).isNull();
        });
    }

    @Test
    void givesNothingForAnOrderWithNoLines() {
        assertThat(SROrderSnapshot.of(new SROrder())).isEmpty();
    }

    @Test
    void replacingThrowsAwayTheOldCopy() {
        SROrder order = new SROrder();
        order.addItem(line("CUS-4343", BomType.A, "1200", null));
        order.replaceApprovedItems(SROrderSnapshot.of(order));
        assertThat(order.getApprovedItems()).hasSize(1);

        order.addItem(line("CUS-4545", BomType.B, "800", null));
        order.replaceApprovedItems(SROrderSnapshot.of(order));

        // two lines now, not three - the first copy was discarded rather than added to
        assertThat(order.getApprovedItems())
                .extracting(item -> item.getSku().getItemCode())
                .containsExactly("CUS-4343", "CUS-4545");
        assertThat(order.getApprovedItems()).allMatch(item -> item.getSrOrder() == order);
    }

    private static OrderedItem line(String itemCode, BomType bomType, String qty, String rate) {
        SKUMaster sku = new SKUMaster();
        sku.setItemCode(itemCode);

        OrderedItem item = new OrderedItem();
        item.setSku(sku);
        item.setBomType(bomType);
        item.setQty(qty == null ? null : new BigDecimal(qty));
        // on the line but never copied: it does not change what has to be bought
        item.setRate(rate == null ? null : new BigDecimal(rate));
        return item;
    }
}
