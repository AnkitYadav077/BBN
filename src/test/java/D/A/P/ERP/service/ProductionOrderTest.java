package D.A.P.ERP.service;

import D.A.P.ERP.entity.BuyerMaster;
import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.CurrencyMaster;
import D.A.P.ERP.entity.PStageMaster;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.entity.VendorMaster;
import D.A.P.ERP.entity.YarnMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.payload.request.BomCreateRequest;
import D.A.P.ERP.payload.request.BomYarnRequest;
import D.A.P.ERP.payload.request.OrderedItemRequest;
import D.A.P.ERP.payload.request.ProductionOrderCreateRequest;
import D.A.P.ERP.payload.request.ProductionOrderItemRequest;
import D.A.P.ERP.payload.request.SROrderCreateRequest;
import D.A.P.ERP.payload.request.SkuPstageRequest;
import D.A.P.ERP.payload.response.ProductionOrderItemMaterialResponse;
import D.A.P.ERP.payload.response.ProductionOrderResponse;
import D.A.P.ERP.payload.response.ProductionPlanResponse;
import D.A.P.ERP.payload.response.ProductionPlanSkuResponse;
import D.A.P.ERP.payload.response.ProductionPlanStageResponse;
import D.A.P.ERP.payload.response.SROrderResponse;
import D.A.P.ERP.repo.BuyerMasterRepository;
import D.A.P.ERP.repo.ColourMasterRepository;
import D.A.P.ERP.repo.CurrencyMasterRepository;
import D.A.P.ERP.repo.PStageMasterRepository;
import D.A.P.ERP.repo.SKUMasterRepository;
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
 * Giving production work out, a stage at a time.
 * <p>
 * The fixture is the screen's, cut down to one SKU so the arithmetic is readable: an SR order of
 * 84 pieces of a rug that runs through weaving and then washing. Its BOM puts 0.42 Kg of cotton
 * at the weaving stage and 0.1 Kg of a softener yarn at the washing stage, so the two stages have
 * different material and their balances move apart - which is the thing most worth proving.
 */
@SpringBootTest
@Transactional
class ProductionOrderTest {

    @Autowired ProductionOrderService productionOrderService;
    @Autowired BomService bomService;
    @Autowired SROrderService srOrderService;
    @Autowired SKUMasterService skuMasterService;
    @Autowired SKUMasterRepository skuRepository;
    @Autowired YarnMasterRepository yarnRepository;
    @Autowired UnitMasterRepository unitRepository;
    @Autowired ColourMasterRepository colourRepository;
    @Autowired PStageMasterRepository pstageRepository;
    @Autowired BuyerMasterRepository buyerRepository;
    @Autowired CurrencyMasterRepository currencyRepository;
    @Autowired VendorMasterRepository vendorRepository;
    @Autowired EntityManager em;

    private String buyerUid;
    private String vendorUid;
    private String orderUid;
    private String skuUid;
    private String weavingUid;
    private String washingUid;
    private String cottonName;
    private String softenerName;
    private String itemCode;

    @BeforeEach
    void fixtures() {
        long stamp = System.nanoTime();

        UnitMaster unit = new UnitMaster();
        unit.setUnitName("TestKg-" + stamp);
        unitRepository.save(unit);

        ColourMaster colour = new ColourMaster();
        colour.setColourName("TestBlue-" + stamp);
        colourRepository.save(colour);

        PStageMaster weaving = new PStageMaster();
        weaving.setPstageName("TestWeaving-" + stamp);
        weavingUid = pstageRepository.save(weaving).getUid();

        PStageMaster washing = new PStageMaster();
        washing.setPstageName("TestWashing-" + stamp);
        washingUid = pstageRepository.save(washing).getUid();

        String cottonUid = yarn("TestCotton", colour, unit, stamp);
        String softenerUid = yarn("TestSoftener", colour, unit, stamp);
        cottonName = "TestCotton-" + stamp;
        softenerName = "TestSoftener-" + stamp;

        SKUMaster sku = new SKUMaster();
        sku.setStyleName("Coral Fleece Throw");
        itemCode = "PPO-TEST-" + stamp;
        sku.setItemCode(itemCode);
        skuUid = skuRepository.save(sku).getUid();

        // the SKU runs through weaving, then washing
        skuMasterService.addPstage(skuUid, new SkuPstageRequest(weavingUid, 1));
        skuMasterService.addPstage(skuUid, new SkuPstageRequest(washingUid, 2));

        // 0.42 Kg of cotton goes in at weaving; 0.1 Kg of softener at washing
        var bom = bomService.create(new BomCreateRequest(skuUid, "A", null,
                List.of(new BomYarnRequest(cottonUid, new BigDecimal("0.42"), null, null,
                                weavingUid, null, null, null),
                        new BomYarnRequest(softenerUid, new BigDecimal("0.1"), null, null,
                                washingUid, null, null, null)),
                null, null));
        bomService.approve(bom.uid());

        CurrencyMaster currency = new CurrencyMaster();
        currency.setCurrencyCode(Long.toString(stamp % 46656, 36).toUpperCase());
        currency.setCurrencyName("TestCurrency-" + stamp);
        BuyerMaster buyer = new BuyerMaster();
        buyer.setBuyerName("TestKmart-" + stamp);
        buyer.setCountry("IN");
        buyer.setCurrency(currencyRepository.save(currency));
        buyerUid = buyerRepository.save(buyer).getUid();

        VendorMaster vendor = new VendorMaster();
        vendor.setSupplierName("TestWeaver-" + stamp);
        vendorUid = vendorRepository.save(vendor).getUid();

        SROrderResponse order = srOrderService.create(new SROrderCreateRequest(
                buyerUid, null, "KM-" + stamp, LocalDate.now(), LocalDate.now().plusDays(90),
                LocalDate.now().plusDays(60), null, null, null,
                // bomType is left off: it cannot be set until the order is approved, and with
                // one BOM on the SKU the fallback picks that one anyway
                List.of(new OrderedItemRequest(skuUid, new BigDecimal("84"), null, null, null,
                        null, null, null))));
        orderUid = order.uid();
        srOrderService.approve(orderUid);
        flush();
    }

    // ---------------------------------------------------------------- step one: the SR orders

    @Test
    void listsOnlyThatBuyersApprovedOrders() {
        var orders = productionOrderService.getSrOrdersByBuyer(buyerUid);

        assertThat(orders).singleElement().satisfies(order -> {
            assertThat(order.uid()).isEqualTo(orderUid);
            assertThat(order.styles()).isEqualTo(1);
            assertThat(order.orderQty()).isEqualByComparingTo("84");
            // the screen prints this under the form as "Ex-factory ..."
            assertThat(order.exFactory()).isEqualTo(LocalDate.now().plusDays(60));
        });
    }

    // ---------------------------------------------------------------- step two: the plan

    @Test
    void givesEveryStageTheSkuRunsThroughInOrder() {
        assertThat(sku(plan(null)).pstages())
                .extracting(ProductionPlanStageResponse::pstageUid,
                        ProductionPlanStageResponse::sequence)
                .containsExactly(tuple(weavingUid, 1), tuple(washingUid, 2));
    }

    @Test
    void putsEachBomLineUnderTheStageItIsConsumedAt() {
        assertThat(stage(plan(null), weavingUid).materials())
                .singleElement()
                .satisfies(line -> {
                    assertThat(line.material()).isEqualTo(cottonName);
                    // per one piece, with the waste already in it
                    assertThat(line.unitQty()).isEqualByComparingTo("0.42");
                });
        assertThat(stage(plan(null), washingUid).materials())
                .singleElement()
                .satisfies(line -> assertThat(line.material()).isEqualTo(softenerName));
    }

    @Test
    void narrowsToOneStageWhenAskedTo() {
        assertThat(sku(plan(weavingUid)).pstages())
                .singleElement()
                .satisfies(stage -> assertThat(stage.pstageUid()).isEqualTo(weavingUid));
    }

    @Test
    void startsWithTheWholeOrderLeftAtEveryStage() {
        ProductionPlanStageResponse weaving = stage(plan(null), weavingUid);

        assertThat(weaving.orderQty()).isEqualByComparingTo("84");
        assertThat(weaving.given()).isEqualByComparingTo("0");
        assertThat(weaving.balance()).isEqualByComparingTo("84");
    }

    // ---------------------------------------------------------------- step three: cutting one

    @Test
    void writesDownTheRawMaterialGoingOutWithJobWork() {
        ProductionOrderResponse po = cut("JOB_WORK", weavingUid, "40");

        assertThat(po.poNo()).startsWith("PPO/");
        assertThat(po.type()).isEqualTo("JOB_WORK");
        assertThat(po.pstageUid()).isEqualTo(weavingUid);
        assertThat(po.pieces()).isEqualByComparingTo("40");
        assertThat(po.items()).singleElement().satisfies(line -> {
            // 40 pieces at 0.42 Kg a piece
            assertThat(line.materials())
                    .extracting(ProductionOrderItemMaterialResponse::material,
                            ProductionOrderItemMaterialResponse::qty)
                    .containsExactly(tuple(cottonName, new BigDecimal("16.8000")));
            assertThat(line.materials().getFirst().forSku()).isEqualTo(itemCode);
        });
    }

    @Test
    void sendsNothingOutOnAStraightPurchase() {
        ProductionOrderResponse po = cut("PURCHASE", weavingUid, "40");

        assertThat(po.items().getFirst().materials()).isEmpty();
    }

    @Test
    void sendsMaterialOutOnAPurchaseWeSupplyTheMaterialFor() {
        ProductionOrderResponse po = cut("PURCHASE_WITH_RAW_MATERIAL", weavingUid, "40");

        assertThat(po.items().getFirst().materials())
                .singleElement()
                .satisfies(line -> assertThat(line.qty()).isEqualByComparingTo("16.8"));
    }

    @Test
    void sendsOnlyWhatTheBomPutsAtThatStage() {
        // the softener belongs to washing, so a weaving order must not carry it
        assertThat(cut("JOB_WORK", weavingUid, "10").items().getFirst().materials())
                .extracting(ProductionOrderItemMaterialResponse::material)
                .containsExactly(cottonName);
    }

    @Test
    void carriesNoMaterialWhenTheBomSaysNothingAboutTheStage() {
        // a third stage nobody put a BOM line against: pure labour, and that is allowed
        PStageMaster packing = new PStageMaster();
        packing.setPstageName("TestPacking-" + System.nanoTime());
        String packingUid = pstageRepository.save(packing).getUid();
        skuMasterService.addPstage(skuUid, new SkuPstageRequest(packingUid, 3));
        flush();

        assertThat(cut("JOB_WORK", packingUid, "10").items().getFirst().materials()).isEmpty();
    }

    // ---------------------------------------------------------------- the balance

    @Test
    void takesWhatWasGivenOffThatStageAndNoOther() {
        cut("JOB_WORK", weavingUid, "40");
        flush();

        ProductionPlanResponse plan = plan(null);
        assertThat(stage(plan, weavingUid).given()).isEqualByComparingTo("40");
        assertThat(stage(plan, weavingUid).balance()).isEqualByComparingTo("44");
        // washing has not been given out at all, whatever weaving has done
        assertThat(stage(plan, washingUid).given()).isEqualByComparingTo("0");
        assertThat(stage(plan, washingUid).balance()).isEqualByComparingTo("84");
    }

    @Test
    void countsAnOrderNobodyHasApprovedYet() {
        ProductionOrderResponse po = cut("JOB_WORK", weavingUid, "40");
        flush();

        assertThat(po.isApprove()).isFalse();
        assertThat(stage(plan(null), weavingUid).balance()).isEqualByComparingTo("44");
    }

    @Test
    void givesThePiecesBackWhenTheOrderIsDeleted() {
        String uid = cut("JOB_WORK", weavingUid, "40").uid();
        flush();

        productionOrderService.deleteByUid(uid);
        flush();

        assertThat(stage(plan(null), weavingUid).balance()).isEqualByComparingTo("84");
    }

    @Test
    void refusesToGiveOutMoreThanWasOrdered() {
        assertThatThrownBy(() -> cut("JOB_WORK", weavingUid, "85"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("only 84 left");
    }

    @Test
    void addsUpTwoLinesForTheSameSkuBeforeCheckingThem() {
        // 50 and 50 is 100, which is more than the 84 ordered - neither line is over on its own
        assertThatThrownBy(() -> productionOrderService.create(new ProductionOrderCreateRequest(
                LocalDate.now(), vendorUid, weavingUid, "JOB_WORK", null, null, null, null,
                List.of(item("50"), item("50")))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("only 84 left");
    }

    @Test
    void countsWhatEarlierOrdersAlreadyTook() {
        cut("JOB_WORK", weavingUid, "60");
        flush();

        assertThatThrownBy(() -> cut("JOB_WORK", weavingUid, "30"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already given 60");
    }

    // ---------------------------------------------------------------- what gets refused

    @Test
    void refusesAStageTheSkuDoesNotRunThrough() {
        PStageMaster dyeing = new PStageMaster();
        dyeing.setPstageName("TestDyeing-" + System.nanoTime());
        String dyeingUid = pstageRepository.save(dyeing).getUid();
        flush();

        assertThatThrownBy(() -> cut("JOB_WORK", dyeingUid, "10"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("does not go through");
    }

    @Test
    void refusesASkuTheOrderWasNeverApprovedFor() {
        SKUMaster other = new SKUMaster();
        other.setStyleName("Not on the order");
        other.setItemCode("PPO-OTHER-" + System.nanoTime());
        String otherUid = skuRepository.save(other).getUid();
        flush();

        assertThatThrownBy(() -> productionOrderService.create(new ProductionOrderCreateRequest(
                LocalDate.now(), vendorUid, weavingUid, "JOB_WORK", null, null, null, null,
                List.of(new ProductionOrderItemRequest(orderUid, otherUid,
                        new BigDecimal("10"), null, null)))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("no approved line for SKU");
    }

    @Test
    void refusesAnUnknownType() {
        assertThatThrownBy(() -> cut("SOMETHING_ELSE", weavingUid, "10"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("must be JOB_WORK, PURCHASE or PURCHASE_WITH_RAW_MATERIAL");
    }

    // ---------------------------------------------------------------- keeping it as it was

    @Test
    void keepsTheMaterialAsItWasEvenAfterTheBomChanges() {
        String uid = cut("JOB_WORK", weavingUid, "40").uid();
        flush();

        // double what the weaving takes, and approve it
        var bom = bomService.getBySkuUid(skuUid).getFirst();
        bomService.updateYarn(bom.uid(), bom.yarns().getFirst().uid(),
                new D.A.P.ERP.payload.request.BomYarnUpdateRequest(null, new BigDecimal("0.84"),
                        null, null, null, null, null, null));
        bomService.approve(bom.uid());
        flush();

        // the order still says what the vendor was handed on the day
        assertThat(productionOrderService.getByUid(uid).items().getFirst().materials().getFirst()
                .qty()).isEqualByComparingTo("16.8");
        // while a new order would carry the revised figure
        assertThat(stage(plan(null), weavingUid).materials().getFirst().unitQty())
                .isEqualByComparingTo("0.84");
    }

    @Test
    void approvingTwiceChangesNothing() {
        String uid = cut("JOB_WORK", weavingUid, "40").uid();

        assertThat(productionOrderService.approve(uid).isApprove()).isTrue();
        assertThat(productionOrderService.approve(uid).isApprove()).isTrue();
    }

    @Test
    void numbersEachOrderOnceAndNeverRepeatsIt() {
        String first = cut("JOB_WORK", weavingUid, "10").poNo();
        flush();
        String second = cut("JOB_WORK", weavingUid, "10").poNo();

        assertThat(first).isNotEqualTo(second);
        assertThat(first).matches("PPO/\\d{4}/\\d{6,}");
    }

    // ---------------------------------------------------------------- helpers

    private ProductionOrderResponse cut(String type, String pstageUid, String qty) {
        return productionOrderService.create(new ProductionOrderCreateRequest(
                LocalDate.now(), vendorUid, pstageUid, type, LocalDate.now().plusDays(20),
                null, null, null, List.of(item(qty))));
    }

    private ProductionOrderItemRequest item(String qty) {
        return new ProductionOrderItemRequest(orderUid, skuUid, new BigDecimal(qty),
                new BigDecimal("120"), new BigDecimal("5"));
    }

    private ProductionPlanResponse plan(String pstageUid) {
        return productionOrderService.getPlan(orderUid, pstageUid);
    }

    private static ProductionPlanSkuResponse sku(ProductionPlanResponse plan) {
        return plan.skus().getFirst();
    }

    private static ProductionPlanStageResponse stage(ProductionPlanResponse plan, String pstageUid) {
        return sku(plan).pstages().stream()
                .filter(stage -> stage.pstageUid().equals(pstageUid))
                .findFirst()
                .orElseThrow();
    }

    private String yarn(String name, ColourMaster colour, UnitMaster unit, long stamp) {
        YarnMaster yarn = new YarnMaster();
        yarn.setYarnName(name + "-" + stamp);
        yarn.setColour(colour);
        yarn.setUnit(unit);
        return yarnRepository.save(yarn).getUid();
    }

    private static org.assertj.core.groups.Tuple tuple(Object... values) {
        return org.assertj.core.groups.Tuple.tuple(values);
    }

    private void flush() {
        em.flush();
        em.clear();
    }
}
