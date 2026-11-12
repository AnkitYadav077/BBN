package D.A.P.ERP.service;

import D.A.P.ERP.entity.BuyerMaster;
import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.CurrencyMaster;
import D.A.P.ERP.entity.MaterialTypeMaster;
import D.A.P.ERP.entity.PStageMaster;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.entity.SubItemMaster;
import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.entity.VendorMaster;
import D.A.P.ERP.entity.YarnMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.payload.request.BomCreateRequest;
import D.A.P.ERP.payload.request.BomSubItemRequest;
import D.A.P.ERP.payload.request.BomYarnRequest;
import D.A.P.ERP.payload.request.OrderedItemRequest;
import D.A.P.ERP.payload.request.PurchaseOrderCreateRequest;
import D.A.P.ERP.payload.request.PurchaseOrderItemRequest;
import D.A.P.ERP.payload.request.SROrderCreateRequest;
import D.A.P.ERP.payload.request.SubItemBomCreateRequest;
import D.A.P.ERP.payload.response.MaterialStatusResponse;
import D.A.P.ERP.payload.response.PoRequirementBomLineResponse;
import D.A.P.ERP.payload.response.PoRequirementLineResponse;
import D.A.P.ERP.payload.response.PurchaseOrderItemMaterialResponse;
import D.A.P.ERP.payload.response.PurchaseOrderResponse;
import D.A.P.ERP.payload.response.SROrderResponse;
import D.A.P.ERP.repo.BuyerMasterRepository;
import D.A.P.ERP.repo.ColourMasterRepository;
import D.A.P.ERP.repo.CurrencyMasterRepository;
import D.A.P.ERP.repo.MaterialTypeMasterRepository;
import D.A.P.ERP.repo.PStageMasterRepository;
import D.A.P.ERP.repo.SKUMasterRepository;
import D.A.P.ERP.repo.SizeMasterRepository;
import D.A.P.ERP.repo.SubItemMasterRepository;
import D.A.P.ERP.repo.UnitMasterRepository;
import D.A.P.ERP.repo.VendorMasterRepository;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Buying a sub item, either ready made or by sending the work out.
 * <p>
 * The fixture is the screen's: an order of 100 needing 2 of a sub item a piece, so 200 of it.
 * That sub item - the canvas - is made of 1 Kg of one yarn and 0.2 Kg of another per piece, and
 * a second sub item on the same order has no BOM at all, which is what the screen labels "No
 * approved BOM".
 */
@SpringBootTest
@Transactional
class SubItemJobWorkTest {

    @Autowired PurchaseOrderService purchaseOrderService;
    @Autowired BomService bomService;
    @Autowired MaterialRequirementService materialRequirementService;
    @Autowired SubItemBomService subItemBomService;
    @Autowired SROrderService srOrderService;
    @Autowired SKUMasterRepository skuRepository;
    @Autowired SubItemMasterRepository subItemRepository;
    @Autowired YarnMasterRepository yarnRepository;
    @Autowired SizeMasterRepository sizeRepository;
    @Autowired UnitMasterRepository unitRepository;
    @Autowired ColourMasterRepository colourRepository;
    @Autowired MaterialTypeMasterRepository materialTypeRepository;
    @Autowired PStageMasterRepository pstageRepository;
    @Autowired BuyerMasterRepository buyerRepository;
    @Autowired CurrencyMasterRepository currencyRepository;
    @Autowired VendorMasterRepository vendorRepository;
    @Autowired EntityManager em;

    private String canvasUid;
    private String pipingUid;
    private String coneUid;
    private String cottonUid;
    private String colourName;
    private String unitName;
    private String orderUid;
    private String vendorUid;

    @BeforeEach
    void fixtures() {
        long stamp = System.nanoTime();

        UnitMaster unit = new UnitMaster();
        unit.setUnitName("TestKg-" + stamp);
        unitName = unitRepository.save(unit).getUnitName();

        SizeMaster size = new SizeMaster();
        size.setSizeName("TestSize-" + stamp);
        size.setUnit(unit);
        sizeRepository.save(size);

        ColourMaster colour = new ColourMaster();
        colour.setColourName("TestGreige-" + stamp);
        colourName = colourRepository.save(colour).getColourName();

        MaterialTypeMaster materialType = new MaterialTypeMaster();
        materialType.setMaterialTypeName("TestType-" + stamp);
        materialTypeRepository.save(materialType);

        PStageMaster weaving = new PStageMaster();
        weaving.setPstageName("TestWeaving-" + stamp);
        pstageRepository.save(weaving);

        coneUid = yarn("TestCone", colour, stamp);
        cottonUid = yarn("TestCotton", colour, stamp);
        canvasUid = subItem("TestCanvas", colour, size, materialType, unit, stamp);
        pipingUid = subItem("TestPiping", colour, size, materialType, unit, stamp);

        SKUMaster sku = new SKUMaster();
        sku.setStyleName("Test Rug");
        sku.setItemCode("JW-TEST-" + stamp);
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
        vendor.setSupplierName("TestJobWorker-" + stamp);
        vendorUid = vendorRepository.save(vendor).getUid();

        // the canvas is made here, out of two yarns; the piping is not made here at all
        var canvasBom = subItemBomService.create(new SubItemBomCreateRequest(canvasUid, null,
                List.of(new BomYarnRequest(coneUid, new BigDecimal("1"), null, null,
                                weaving.getUid(), null, null, null),
                        new BomYarnRequest(cottonUid, new BigDecimal("0.2"), null, null,
                                weaving.getUid(), null, null, null)),
                null));
        subItemBomService.approve(canvasBom.uid());

        // the SKU needs 2 canvas and 1 piping a piece
        var bom = bomService.create(new BomCreateRequest(skuUid, "A", null, null,
                List.of(new BomSubItemRequest(canvasUid, new BigDecimal("2"), null, null, null),
                        new BomSubItemRequest(pipingUid, new BigDecimal("1"), null, null, null)),
                null));
        bomService.approve(bom.uid());

        SROrderResponse order = srOrderService.create(new SROrderCreateRequest(
                buyerUid, null, "PO-JW", LocalDate.now(), LocalDate.now().plusDays(90),
                LocalDate.now().plusDays(60), null, null, null,
                List.of(new OrderedItemRequest(skuUid, new BigDecimal("100"), null, null, null,
                        null, null, null))));
        orderUid = order.uid();
        srOrderService.approve(orderUid);
        flush();
    }

    // ---------------------------------------------------------------- asking with the BOM

    @Test
    void leavesTheBomOutUnlessItIsAskedFor() {
        assertThat(line(canvasUid, false).bom()).isEmpty();
        // whether there is one to ask for is said either way, for the "No approved BOM" label
        assertThat(line(canvasUid, false).bomApproved()).isTrue();
    }

    @Test
    void givesWhatTheSubItemIsMadeOfPerOneOfIt() {
        PoRequirementLineResponse canvas = line(canvasUid, true);

        assertThat(canvas.required()).isEqualByComparingTo("200");
        assertThat(canvas.bom())
                .extracting(PoRequirementBomLineResponse::materialUid,
                        PoRequirementBomLineResponse::perUnitQty)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(coneUid, new BigDecimal("1.0000")),
                        org.assertj.core.groups.Tuple.tuple(cottonUid, new BigDecimal("0.2000")));
        // per one, so 34 of them needs 34 and 6.8 - which is what the screen works out
        assertThat(canvas.bom().getFirst().stage()).isNotNull();
    }

    @Test
    void saysWhenASubItemHasNoApprovedBom() {
        PoRequirementLineResponse piping = line(pipingUid, true);

        assertThat(piping.bomApproved()).isFalse();
        assertThat(piping.bom()).isEmpty();
    }

    // ---------------------------------------------------------------- sending the work out

    @Test
    void writesDownTheRawMaterialGoingOutWithAJobWorkOrder() {
        PurchaseOrderResponse po = cut(canvasUid, "34", "JOB_WORK");

        assertThat(po.items()).singleElement().satisfies(line -> {
            assertThat(line.subItemType()).isEqualTo("JOB_WORK");
            // 34 canvas needs 34 of the one and 6.8 of the other
            assertThat(line.materials())
                    .extracting(PurchaseOrderItemMaterialResponse::material,
                            PurchaseOrderItemMaterialResponse::qty)
                    .containsExactly(
                            org.assertj.core.groups.Tuple.tuple(name("TestCone"), new BigDecimal("34.0000")),
                            org.assertj.core.groups.Tuple.tuple(name("TestCotton"), new BigDecimal("6.8000")));
            // every one of them says which sub item it is going out to make
            assertThat(line.materials()).allSatisfy(material ->
                    assertThat(material.forMaterial()).isEqualTo(name("TestCanvas")));
        });
    }

    @Test
    void sendsNothingOutWhenTheSubItemIsBoughtReadyMade() {
        PurchaseOrderResponse po = cut(canvasUid, "34", "PURCHASE");

        assertThat(po.items().getFirst().subItemType()).isEqualTo("PURCHASE");
        assertThat(po.items().getFirst().materials()).isEmpty();
    }

    @Test
    void refusesToSendOutASubItemNobodyHasSaidHowToMake() {
        assertThatThrownBy(() -> cut(pipingUid, "10", "JOB_WORK"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("no approved BOM");
    }

    @Test
    void stillBuysAPipingThatCannotBeJobWorked() {
        // nothing says how to make it, but it can still be bought
        assertThat(cut(pipingUid, "10", "PURCHASE").items().getFirst().subItemType())
                .isEqualTo("PURCHASE");
    }

    @Test
    void keepsTheMaterialAsItWasEvenAfterTheBomChanges() {
        PurchaseOrderResponse po = cut(canvasUid, "34", "JOB_WORK");
        String poUid = po.uid();
        flush();

        // double what the canvas takes, and approve it
        var bom = subItemBomService.getBySubItemUid(canvasUid);
        subItemBomService.updateYarn(bom.uid(), bom.yarns().getFirst().uid(),
                new D.A.P.ERP.payload.request.BomYarnUpdateRequest(null, new BigDecimal("2"),
                        null, null, null, null, null, null));
        subItemBomService.approve(bom.uid());
        flush();

        // what was promised to the job worker has not moved
        assertThat(purchaseOrderService.getByUid(poUid).items().getFirst().materials())
                .extracting(PurchaseOrderItemMaterialResponse::qty)
                .containsExactly(new BigDecimal("34.0000"), new BigDecimal("6.8000"));
    }

    @Test
    void stillRefusesMoreThanTheRequirement() {
        assertThatThrownBy(() -> cut(canvasUid, "201", "JOB_WORK"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("only 200 left to order");
    }

    // ------------------------------------------------- only sub items are made or bought

    @Test
    void refusesJobWorkOrPurchaseOnAYarnLine() {
        // the cone reaches the order through the canvas's BOM, so there is a yarn line to try
        assertThatThrownBy(() -> purchaseOrderService.create(new PurchaseOrderCreateRequest(
                null, null, null, null,
                List.of(new PurchaseOrderItemRequest(orderUid, vendorUid, null, null, coneUid, colourName, null, null, "JOB_WORK",
                        new BigDecimal("10"), null, null)))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("subItemType is only for a sub item, not for yarn");
    }

    @Test
    void leavesSubItemTypeEmptyOnAYarnLine() {
        PurchaseOrderResponse po = purchaseOrderService.create(new PurchaseOrderCreateRequest(
                null, null, null, null,
                List.of(new PurchaseOrderItemRequest(orderUid, vendorUid, null, null, coneUid, colourName, null, null, null,
                        new BigDecimal("10"), null, null)))).getFirst();

        assertThat(po.items().getFirst().subItemType()).isNull();
        // and nothing goes out with it - yarn is bought, not made for us
        assertThat(po.items().getFirst().materials()).isEmpty();
    }

    // ---------------------------------------------------------------- on the material status

    @Test
    void saysOnTheMaterialStatusWhetherEachOrderWasJobWorkOrPurchase() {
        cut(canvasUid, "120", "JOB_WORK");
        flush();
        cut(canvasUid, "80", "PURCHASE");
        flush();

        assertThat(statusFor(canvasUid)).hasSize(2);
        assertThat(statusFor(canvasUid))
                .extracting(MaterialStatusResponse::subItemType,
                        MaterialStatusResponse::orderQty)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("JOB_WORK", new BigDecimal("120.0000")),
                        org.assertj.core.groups.Tuple.tuple("PURCHASE", new BigDecimal("80.0000")));
    }

    @Test
    void splitsOneOrderThatBoughtTheSameSubItemBothWays() {
        // 120 sent out and 80 bought, on one purchase order
        purchaseOrderService.create(new PurchaseOrderCreateRequest(
                null, null, null, null,
                List.of(new PurchaseOrderItemRequest(orderUid, vendorUid, null, null, canvasUid, colourName, unitName, null,
                                "JOB_WORK", new BigDecimal("120"), null, null),
                        new PurchaseOrderItemRequest(orderUid, vendorUid, null, null, canvasUid, colourName, unitName, null,
                                "PURCHASE", new BigDecimal("80"), null, null))));
        flush();

        List<MaterialStatusResponse> status = statusFor(canvasUid);

        assertThat(status).hasSize(2);
        // both name the same order - there is only one - and differ by how it bought
        assertThat(status).extracting(MaterialStatusResponse::poNo)
                .containsOnly(status.getFirst().poNo());
        assertThat(status).extracting(MaterialStatusResponse::subItemType)
                .containsExactlyInAnyOrder("JOB_WORK", "PURCHASE");
    }

    @Test
    void leavesSubItemTypeEmptyOnAMaterialThatIsNotASubItem() {
        // the cone is yarn, so the question never arises for it
        assertThat(materialRequirementService.getByOrderUid(orderUid).materialStatus())
                .filteredOn(row -> row.materialUid().equals(coneUid))
                .allSatisfy(row -> assertThat(row.subItemType()).isNull());
    }

    // ---------------------------------------------------------------- helpers

    private List<MaterialStatusResponse> statusFor(String materialUid) {
        return materialRequirementService.getByOrderUid(orderUid).materialStatus().stream()
                .filter(row -> row.materialUid().equals(materialUid))
                .toList();
    }

    private PoRequirementLineResponse line(String materialUid, boolean withBom) {
        return purchaseOrderService.getRequirements(orderUid, "SUB_ITEM", withBom).items().stream()
                .filter(l -> l.materialUid().equals(materialUid))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no requirement row for " + materialUid));
    }

    private PurchaseOrderResponse cut(String materialUid, String qty, String subItemType) {
        return purchaseOrderService.create(new PurchaseOrderCreateRequest(
                null, null, null, null,
                List.of(new PurchaseOrderItemRequest(orderUid, vendorUid, null, null, materialUid, colourName, unitName, null,
                        subItemType, new BigDecimal(qty), null, null)))).getFirst();
    }

    private String yarn(String base, ColourMaster colour, long stamp) {
        YarnMaster yarn = new YarnMaster();
        yarn.setYarnName(base + "-" + stamp);
        yarn.setColour(colour);
        return yarnRepository.save(yarn).getUid();
    }

    private String subItem(String base, ColourMaster colour, SizeMaster size,
                           MaterialTypeMaster materialType, UnitMaster unit, long stamp) {
        SubItemMaster item = new SubItemMaster();
        item.setItemName(base + "-" + stamp);
        item.setColour(colour);
        item.setSize(size);
        item.setMaterialType(materialType);
        item.setUnit(unit);
        return subItemRepository.save(item).getUid();
    }

    /** The stamped name of a fixture, for comparing against what comes back. */
    private String name(String base) {
        return subItemRepository.findByUid(canvasUid)
                .map(c -> base + c.getItemName().substring(c.getItemName().lastIndexOf('-')))
                .orElseThrow();
    }

    private void flush() {
        em.flush();
        em.clear();
    }
}
