package D.A.P.ERP.service;

import D.A.P.ERP.entity.BuyerMaster;
import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.CurrencyMaster;
import D.A.P.ERP.entity.ItemTypeMaster;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.entity.SubItemMaster;
import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.entity.VendorMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.payload.request.BomCreateRequest;
import D.A.P.ERP.payload.request.BomSubItemRequest;
import D.A.P.ERP.payload.request.OrderedItemRequest;
import D.A.P.ERP.payload.request.PurchaseOrderCreateRequest;
import D.A.P.ERP.payload.request.PurchaseOrderItemRequest;
import D.A.P.ERP.payload.request.SROrderCreateRequest;
import D.A.P.ERP.payload.response.MaterialStatusResponse;
import D.A.P.ERP.payload.response.PoRequirementLineResponse;
import D.A.P.ERP.payload.response.PurchaseOrderResponse;
import D.A.P.ERP.payload.response.SROrderResponse;
import D.A.P.ERP.repo.BuyerMasterRepository;
import D.A.P.ERP.repo.ColourMasterRepository;
import D.A.P.ERP.repo.CurrencyMasterRepository;
import D.A.P.ERP.repo.ItemTypeMasterRepository;
import D.A.P.ERP.repo.SKUMasterRepository;
import D.A.P.ERP.repo.SizeMasterRepository;
import D.A.P.ERP.repo.SubItemMasterRepository;
import D.A.P.ERP.repo.UnitMasterRepository;
import D.A.P.ERP.repo.VendorMasterRepository;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Buying sub items, which has one rule the other two do not: a sub item is either bought ready
 * made or sent out to be made, and which of the two is decided when the order is cut rather
 * than once on the master. The same sub item can be job worked this month and bought the next.
 * <p>
 * The fixture is one SKU on an order of 100, needing 2 of a sub item a piece, so 200 required.
 */
@SpringBootTest
@Transactional
class SubItemPurchaseOrderTest {

    @Autowired PurchaseOrderService purchaseOrderService;
    @Autowired BomService bomService;
    @Autowired MaterialRequirementService materialRequirementService;
    @Autowired SROrderService srOrderService;
    @Autowired SKUMasterRepository skuRepository;
    @Autowired SubItemMasterRepository subItemRepository;
    @Autowired SizeMasterRepository sizeRepository;
    @Autowired UnitMasterRepository unitRepository;
    @Autowired ColourMasterRepository colourRepository;
    @Autowired ItemTypeMasterRepository itemTypeRepository;
    @Autowired BuyerMasterRepository buyerRepository;
    @Autowired CurrencyMasterRepository currencyRepository;
    @Autowired VendorMasterRepository vendorRepository;
    @Autowired EntityManager em;

    private String panelUid;
    private String colourName;
    private String unitName;
    private String orderUid;
    private String vendorUid;

    @BeforeEach
    void fixtures() {
        long stamp = System.nanoTime();

        UnitMaster unit = new UnitMaster();
        unit.setUnitName("TestPcs-" + stamp);
        unitName = unitRepository.save(unit).getUnitName();

        SizeMaster size = new SizeMaster();
        size.setSizeName("TestPanelSize-" + stamp);
        size.setUnit(unit);

        ColourMaster colour = new ColourMaster();
        colour.setColourName("TestIvory-" + stamp);
        colourName = colourRepository.save(colour).getColourName();

        ItemTypeMaster itemType = new ItemTypeMaster();
        itemType.setItemTypeName("TestType-" + stamp);

        SubItemMaster panel = new SubItemMaster();
        panel.setItemName("TestPanel-" + stamp);
        panel.setColour(colour);
        panel.setSize(sizeRepository.save(size));
        panel.setItemType(itemTypeRepository.save(itemType));
        panel.setUnit(unit);
        panelUid = subItemRepository.save(panel).getUid();

        SKUMaster sku = new SKUMaster();
        sku.setStyleName("Test Rug");
        sku.setItemCode("SI-TEST-" + stamp);
        String skuUid = skuRepository.save(sku).getUid();

        CurrencyMaster currency = new CurrencyMaster();
        currency.setCurrencyCode(Long.toString(stamp % 46656, 36).toUpperCase());
        currency.setCurrencyName("TestCurrency-" + stamp);
        BuyerMaster buyer = new BuyerMaster();
        buyer.setBuyerName("TestBuyer-" + stamp);
        buyer.setCountry("IN");
        buyer.setCurrency(currencyRepository.save(currency));
        String buyerUid = buyerRepository.save(buyer).getUid();

        VendorMaster vendor = new VendorMaster();
        vendor.setSupplierName("TestMaker-" + stamp);
        vendorUid = vendorRepository.save(vendor).getUid();

        var bom = bomService.create(new BomCreateRequest(skuUid, "A", null, null,
                List.of(new BomSubItemRequest(panelUid, new BigDecimal("2"), null, null, null)),
                null));
        bomService.approve(bom.uid());

        SROrderResponse order = srOrderService.create(new SROrderCreateRequest(
                buyerUid, null, "PO-SI", LocalDate.now(), LocalDate.now().plusDays(90),
                LocalDate.now().plusDays(60), null, null, null,
                List.of(new OrderedItemRequest(skuUid, new BigDecimal("100"), null, null, null,
                        null, null, null))));
        orderUid = order.uid();
        srOrderService.approve(orderUid);
        flush();
    }

    @Test
    void worksOutWhatSubItemsTheOrderNeeds() {
        PoRequirementLineResponse line = requirement();

        assertThat(line.materialType()).isEqualTo("SUB_ITEM");
        assertThat(line.required()).isEqualByComparingTo("200");
        assertThat(line.balance()).isEqualByComparingTo("200");
        // a sub item has a colour of its own, unlike an accessory
        assertThat(line.colour()).isEqualTo(colourName);
    }

    @Test
    void cutsOneOrderAsJobWorkAndAnotherAsPurchase() {
        PurchaseOrderResponse jobWork = cut("120", "JOB_WORK");
        flush();
        PurchaseOrderResponse purchase = cut("80", "purchase");
        flush();

        assertThat(jobWork.items().getFirst().subItemType()).isEqualTo("JOB_WORK");
        // sent in lower case and still understood
        assertThat(purchase.items().getFirst().subItemType()).isEqualTo("PURCHASE");
        // the same sub item, decided differently on each order, and both off the one balance
        assertThat(requirement().balance()).isEqualByComparingTo("0");
    }

    @Test
    void allowsASubItemOrderWithoutSayingWhich() {
        // nobody has decided yet, which is allowed - it is not a required field
        assertThat(cut("50", null).items().getFirst().subItemType()).isNull();
    }

    @Test
    void stillRefusesMoreThanTheRequirement() {
        assertThatThrownBy(() -> cut("201", "PURCHASE"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("only 200 left to order");
    }

    @Test
    void refusesAWordThatIsNeitherJobWorkNorPurchase() {
        assertThatThrownBy(() -> cut("10", "RENTAL"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------------------------------------------------------------- on the status screen

    @Test
    void saysOnTheMaterialStatusWhetherEachOrderWasJobWorkOrPurchase() {
        cut("120", "JOB_WORK");
        flush();
        cut("80", "PURCHASE");
        flush();

        List<MaterialStatusResponse> status = materialRequirementService.getByOrderUid(orderUid)
                .materialStatus().stream()
                .filter(row -> row.materialUid().equals(panelUid))
                .toList();

        assertThat(status).hasSize(2);
        assertThat(status).extracting(MaterialStatusResponse::subItemType,
                        MaterialStatusResponse::orderQty)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("JOB_WORK", new BigDecimal("120.0000")),
                        org.assertj.core.groups.Tuple.tuple("PURCHASE", new BigDecimal("80.0000")));
    }

    @Test
    void splitsOneOrderThatBoughtTheSameSubItemBothWays() {
        // 120 sent out and 80 bought, on one purchase order
        purchaseOrderService.create(new PurchaseOrderCreateRequest(
                orderUid, vendorUid, null, null, null, null, null, null,
                List.of(new PurchaseOrderItemRequest(panelUid, colourName, unitName, null,
                                "JOB_WORK", new BigDecimal("120"), null, null),
                        new PurchaseOrderItemRequest(panelUid, colourName, unitName, null,
                                "PURCHASE", new BigDecimal("80"), null, null))));
        flush();

        List<MaterialStatusResponse> status = materialRequirementService.getByOrderUid(orderUid)
                .materialStatus().stream()
                .filter(row -> row.materialUid().equals(panelUid))
                .toList();

        // one order, but two different things bought, so two rows rather than one lumped together
        assertThat(status).hasSize(2);
        // both rows name the same order, because there is only one - they differ by how it bought
        assertThat(status).extracting(MaterialStatusResponse::poNo).containsOnly(status.getFirst().poNo());
        assertThat(status).extracting(MaterialStatusResponse::subItemType,
                        MaterialStatusResponse::orderQty)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("JOB_WORK", new BigDecimal("120.0000")),
                        org.assertj.core.groups.Tuple.tuple("PURCHASE", new BigDecimal("80.0000")));
    }

    // ---------------------------------------------------------------- helpers

    private PoRequirementLineResponse requirement() {
        return purchaseOrderService.getRequirements(orderUid, "SUB_ITEM").items().getFirst();
    }

    private PurchaseOrderResponse cut(String qty, String subItemType) {
        return purchaseOrderService.create(new PurchaseOrderCreateRequest(
                orderUid, vendorUid, null, null, null, null, null, null,
                List.of(new PurchaseOrderItemRequest(panelUid, colourName, unitName, null,
                        subItemType, new BigDecimal(qty), null, null))));
    }

    private void flush() {
        em.flush();
        em.clear();
    }
}
