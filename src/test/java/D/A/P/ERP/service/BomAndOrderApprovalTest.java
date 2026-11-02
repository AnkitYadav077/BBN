package D.A.P.ERP.service;

import D.A.P.ERP.entity.BuyerMaster;
import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.CurrencyMaster;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.YarnMaster;
import D.A.P.ERP.payload.request.BomCreateRequest;
import D.A.P.ERP.payload.request.BomYarnRequest;
import D.A.P.ERP.payload.request.OrderedItemRequest;
import D.A.P.ERP.payload.request.OrderedItemUpdateRequest;
import D.A.P.ERP.payload.request.SROrderCreateRequest;
import D.A.P.ERP.payload.response.BomResponse;
import D.A.P.ERP.payload.response.MaterialLineResponse;
import D.A.P.ERP.payload.response.MaterialRequirementResponse;
import D.A.P.ERP.payload.response.SROrderResponse;
import D.A.P.ERP.repo.BuyerMasterRepository;
import D.A.P.ERP.repo.ColourMasterRepository;
import D.A.P.ERP.repo.CurrencyMasterRepository;
import D.A.P.ERP.repo.SKUMasterRepository;
import D.A.P.ERP.repo.YarnMasterRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Two reported problems, checked against the real services and the real database.
 * <p>
 * The first: a SKU with BOMs A and B, where removing a line from B was said to remove it from A
 * as well. The second: an order approved on BOM A and then moved to B, where the requirements
 * should go on showing A until the move is approved.
 * <p>
 * Each test rolls back, so nothing is left behind.
 */
@SpringBootTest
@Transactional
class BomAndOrderApprovalTest {

    @Autowired BomService bomService;
    @Autowired SROrderService srOrderService;
    @Autowired MaterialRequirementService materialRequirementService;
    @Autowired SKUMasterRepository skuRepository;
    @Autowired YarnMasterRepository yarnRepository;
    @Autowired ColourMasterRepository colourRepository;
    @Autowired CurrencyMasterRepository currencyRepository;
    @Autowired BuyerMasterRepository buyerRepository;
    @Autowired EntityManager em;

    private String skuUid;
    private String yarnAUid;
    private String yarnBUid;
    private String buyerUid;

    @BeforeEach
    void fixtures() {
        ColourMaster colour = new ColourMaster();
        colour.setColourName("TestIvory-" + System.nanoTime());
        colourRepository.save(colour);

        YarnMaster yarnA = new YarnMaster();
        yarnA.setYarnName("TestCotton-" + System.nanoTime());
        yarnA.setColour(colour);
        yarnAUid = yarnRepository.save(yarnA).getUid();

        YarnMaster yarnB = new YarnMaster();
        yarnB.setYarnName("TestPoly-" + System.nanoTime());
        yarnB.setColour(colour);
        yarnBUid = yarnRepository.save(yarnB).getUid();

        SKUMaster sku = new SKUMaster();
        sku.setStyleName("Test Cushion");
        sku.setItemCode("TEST-" + System.nanoTime());
        skuUid = skuRepository.save(sku).getUid();

        CurrencyMaster currency = new CurrencyMaster();
        // the code is three characters and unique, so it is built from the clock
        currency.setCurrencyCode(Long.toString(System.nanoTime() % 46656, 36).toUpperCase());
        currency.setCurrencyName("TestCurrency-" + System.nanoTime());

        BuyerMaster buyer = new BuyerMaster();
        buyer.setCurrency(currencyRepository.save(currency));
        buyer.setBuyerName("TestBuyer-" + System.nanoTime());
        buyer.setBuyerCode("TB-" + System.nanoTime());
        buyer.setCountry("UK");
        buyerUid = buyerRepository.save(buyer).getUid();

        flush();
    }

    // ---------------------------------------------------------------- issue 1

    @Test
    void removingALineFromOneBomLeavesTheOtherBomAlone() {
        BomResponse a = createBom("A", yarnAUid, "1.5");
        BomResponse b = createBom("B", yarnAUid, "2.5");
        flush();

        // the same yarn on both, but they are two separate rows
        assertThat(a.yarns()).singleElement().extracting("uid")
                .isNotEqualTo(b.yarns().getFirst().uid());

        bomService.deleteYarn(b.uid(), b.yarns().getFirst().uid());
        flush();

        assertThat(bomService.getByUid(b.uid()).yarns()).isEmpty();
        assertThat(bomService.getByUid(a.uid()).yarns())
                .singleElement()
                .extracting("yarnUid", "qty")
                .containsExactly(yarnAUid, new BigDecimal("1.5000"));
    }

    @Test
    void aLineOfOneBomCannotBeDeletedThroughAnother() {
        BomResponse a = createBom("A", yarnAUid, "1.5");
        BomResponse b = createBom("B", yarnBUid, "2.5");
        flush();

        String aLineUid = a.yarns().getFirst().uid();
        // asking B to delete A's line is refused rather than silently reaching across
        org.assertj.core.api.Assertions
                .assertThatThrownBy(() -> bomService.deleteYarn(b.uid(), aLineUid))
                .hasMessageContaining(aLineUid);

        flush();
        assertThat(bomService.getByUid(a.uid()).yarns()).hasSize(1);
    }

    @Test
    void addingALineToOneBomDoesNotAddItToTheOther() {
        BomResponse a = createBom("A", yarnAUid, "1.5");
        BomResponse b = createBom("B", yarnBUid, "2.5");
        flush();

        bomService.addYarn(b.uid(), new BomYarnRequest(yarnAUid, new BigDecimal("9"), null,
                null, null, null, null, null));
        flush();

        assertThat(bomService.getByUid(b.uid()).yarns()).hasSize(2);
        assertThat(bomService.getByUid(a.uid()).yarns()).hasSize(1);
    }

    // ---------------------------------------------------------------- issue 2

    @Test
    void movingAnOrderLineToAnotherBomKeepsShowingTheApprovedOneUntilItIsApproved() {
        BomResponse a = createBom("A", yarnAUid, "1.5");
        BomResponse b = createBom("B", yarnBUid, "2.5");
        bomService.approve(a.uid());
        bomService.approve(b.uid());
        flush();

        // an order for 100, approved on BOM A
        SROrderResponse order = srOrderService.create(new SROrderCreateRequest(
                buyerUid, null, "PO-TEST", LocalDate.now(), LocalDate.now().plusDays(30), null,
                null, null, null,
                List.of(new OrderedItemRequest(skuUid, new BigDecimal("100"), null, null, null,
                        null, null, null))));
        String orderUid = order.uid();
        String itemUid = order.items().getFirst().uid();

        srOrderService.approve(orderUid);
        flush();
        // approving picks the SKU's most recent BOM, which is B; move it to A and approve that
        srOrderService.updateItem(orderUid, itemUid, bomTypeOnly("A"));
        srOrderService.approve(orderUid);
        flush();

        assertThat(materialsOf(orderUid))
                .extracting(MaterialLineResponse::materialUid, MaterialLineResponse::reqdQty)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(yarnAUid, new BigDecimal("150.0000")));

        // now move it to B - this is the edit the issue is about
        srOrderService.updateItem(orderUid, itemUid, bomTypeOnly("B"));
        flush();

        MaterialRequirementResponse pending = materialRequirementService.getByOrderUid(orderUid);
        // the order went back for approval ...
        assertThat(srOrderService.getByUid(orderUid).isApprove()).isFalse();
        // ... and until it is approved the requirements are still A's, not B's
        assertThat(pending.skus()).singleElement()
                .extracting("bomType").isEqualTo("A");
        assertThat(pending.skus().getFirst().materials())
                .extracting(MaterialLineResponse::materialUid, MaterialLineResponse::reqdQty)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(yarnAUid, new BigDecimal("150.0000")));

        // approving the move is what makes B's materials appear
        srOrderService.approve(orderUid);
        flush();

        assertThat(materialsOf(orderUid))
                .extracting(MaterialLineResponse::materialUid, MaterialLineResponse::reqdQty)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(yarnBUid, new BigDecimal("250.0000")));
    }

    @Test
    void anEditedOrderStaysOnTheRequirementsList() {
        BomResponse a = createBom("A", yarnAUid, "1.5");
        bomService.approve(a.uid());
        flush();

        SROrderResponse order = srOrderService.create(new SROrderCreateRequest(
                buyerUid, null, "PO-TEST2", LocalDate.now(), LocalDate.now().plusDays(30), null,
                null, null, null,
                List.of(new OrderedItemRequest(skuUid, new BigDecimal("100"), null, null, null,
                        null, null, null))));
        String orderUid = order.uid();
        srOrderService.approve(orderUid);
        flush();

        assertThat(listedUids()).contains(orderUid);

        // change the quantity, which sends it back for approval
        srOrderService.updateItem(order.uid(), order.items().getFirst().uid(),
                new OrderedItemUpdateRequest(null, new BigDecimal("200"), null, null, null, null,
                        null, null));
        flush();

        assertThat(srOrderService.getByUid(orderUid).isApprove()).isFalse();
        // still listed, and still showing what was approved
        assertThat(listedUids()).contains(orderUid);
        assertThat(materialsOf(orderUid)).singleElement()
                .extracting(MaterialLineResponse::reqdQty)
                .isEqualTo(new BigDecimal("150.0000"));

        srOrderService.approve(orderUid);
        flush();
        assertThat(materialsOf(orderUid)).singleElement()
                .extracting(MaterialLineResponse::reqdQty)
                .isEqualTo(new BigDecimal("300.0000"));
    }

    @Test
    void anOrderNeverApprovedIsNotListedAndHasNoMaterials() {
        BomResponse a = createBom("A", yarnAUid, "1.5");
        bomService.approve(a.uid());
        flush();

        SROrderResponse order = srOrderService.create(new SROrderCreateRequest(
                buyerUid, null, "PO-TEST3", LocalDate.now(), LocalDate.now().plusDays(30), null,
                null, null, null,
                List.of(new OrderedItemRequest(skuUid, new BigDecimal("100"), null, null, null,
                        null, null, null))));
        flush();

        assertThat(listedUids()).doesNotContain(order.uid());
        assertThat(materialRequirementService.getByOrderUid(order.uid()).skus()).isEmpty();
    }

    // ---------------------------------------------------------------- helpers

    private BomResponse createBom(String type, String yarnUid, String qty) {
        return bomService.create(new BomCreateRequest(skuUid, type, null,
                List.of(new BomYarnRequest(yarnUid, new BigDecimal(qty), null, null, null, null,
                        null, null)),
                null, null));
    }

    private static OrderedItemUpdateRequest bomTypeOnly(String bomType) {
        return new OrderedItemUpdateRequest(null, null, null, null, null, null, null, bomType);
    }

    private List<MaterialLineResponse> materialsOf(String orderUid) {
        return materialRequirementService.getByOrderUid(orderUid)
                .skus().getFirst().materials();
    }

    private List<String> listedUids() {
        return materialRequirementService.getOrders().stream().map(o -> o.srUid()).toList();
    }

    /** Pushes everything to the database and empties the session, so the next read reloads. */
    private void flush() {
        em.flush();
        em.clear();
    }
}
