package D.A.P.ERP.service;

import D.A.P.ERP.entity.BuyerMaster;
import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.CurrencyMaster;
import D.A.P.ERP.entity.PurchaseOrder;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.VendorMaster;
import D.A.P.ERP.entity.YarnMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.payload.request.BomCreateRequest;
import D.A.P.ERP.payload.request.BomYarnRequest;
import D.A.P.ERP.payload.request.OrderedItemRequest;
import D.A.P.ERP.payload.request.PurchaseOrderCreateRequest;
import D.A.P.ERP.payload.request.PurchaseOrderItemRequest;
import D.A.P.ERP.payload.response.MaterialStatusResponse;
import D.A.P.ERP.payload.response.PoRequirementLineResponse;
import D.A.P.ERP.payload.response.PoRequirementResponse;
import D.A.P.ERP.payload.response.PurchaseOrderResponse;
import D.A.P.ERP.payload.response.SROrderResponse;
import D.A.P.ERP.repo.BuyerMasterRepository;
import D.A.P.ERP.repo.ColourMasterRepository;
import D.A.P.ERP.repo.CurrencyMasterRepository;
import D.A.P.ERP.repo.SKUMasterRepository;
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
 * Cutting purchase orders against what an SR order needs.
 * <p>
 * The fixture is the one from the brief: two SKUs on one order, both made of the same yarn, so
 * the requirement for it is the two added together - 150 plus 30, or 180. Everything here is
 * about what happens to that 180 as orders are cut against it.
 * <p>
 * Each test rolls back, so nothing is left behind.
 */
@SpringBootTest
@Transactional
class PurchaseOrderTest {

    @Autowired PurchaseOrderService purchaseOrderService;
    @Autowired BomService bomService;
    @Autowired MaterialRequirementService materialRequirementService;
    @Autowired SROrderService srOrderService;
    @Autowired SKUMasterRepository skuRepository;
    @Autowired YarnMasterRepository yarnRepository;
    @Autowired ColourMasterRepository colourRepository;
    @Autowired BuyerMasterRepository buyerRepository;
    @Autowired CurrencyMasterRepository currencyRepository;
    @Autowired VendorMasterRepository vendorRepository;
    @Autowired D.A.P.ERP.repo.PurchaseOrderRepository purchaseOrderRepository;
    @Autowired D.A.P.ERP.repo.SROrderRepository srOrderRepository;
    @Autowired EntityManager em;

    private String sharedYarnUid;
    private String otherYarnUid;
    private String colourName;
    private String orderUid;
    private String vendorAUid;
    private String vendorBUid;

    @BeforeEach
    void fixtures() {
        ColourMaster colour = new ColourMaster();
        colour.setColourName("TestBlack-" + System.nanoTime());
        colourName = colourRepository.save(colour).getColourName();

        sharedYarnUid = yarn("TestJute", colour);
        otherYarnUid = yarn("TestCotton", colour);

        String skuOneUid = sku("TEST-A");
        String skuTwoUid = sku("TEST-B");

        CurrencyMaster currency = new CurrencyMaster();
        currency.setCurrencyCode(Long.toString(System.nanoTime() % 46656, 36).toUpperCase());
        currency.setCurrencyName("TestCurrency-" + System.nanoTime());

        BuyerMaster buyer = new BuyerMaster();
        buyer.setBuyerName("TestBuyer-" + System.nanoTime());
        buyer.setBuyerCode("TB-" + System.nanoTime());
        buyer.setCountry("IN");
        buyer.setCurrency(currencyRepository.save(currency));
        String buyerUid = buyerRepository.save(buyer).getUid();

        vendorAUid = vendor("VA");
        vendorBUid = vendor("VB");

        // SKU A needs 1.5 of the shared yarn a piece, SKU B needs 0.3 - and 0.5 of another
        approvedBom(skuOneUid, sharedYarnUid, "1.5", null);
        approvedBom(skuTwoUid, sharedYarnUid, "0.3", otherYarnUid);

        SROrderResponse order = srOrderService.create(new SROrderCreateRequestFixture(
                buyerUid, skuOneUid, skuTwoUid).build());
        orderUid = order.uid();
        srOrderService.approve(orderUid);
        flush();
    }

    // ---------------------------------------------------------------- what is needed

    @Test
    void addsTheSameYarnUpAcrossEverySkuThatUsesIt() {
        PoRequirementResponse requirements = yarnRequirements();

        PoRequirementLineResponse shared = line(requirements, sharedYarnUid);
        // 1.5 x 100 on one SKU plus 0.3 x 100 on the other
        assertThat(shared.required()).isEqualByComparingTo("180");
        assertThat(shared.ordered()).isEqualByComparingTo("0");
        assertThat(shared.balance()).isEqualByComparingTo("180");
        // one row, naming both the SKUs that need it
        assertThat(shared.usedIn()).containsExactlyInAnyOrder("TEST-A", "TEST-B");

        assertThat(line(requirements, otherYarnUid).required()).isEqualByComparingTo("50");
    }

    @Test
    void carriesTheOrdersOwnDetailsOnTheHeader() {
        PoRequirementResponse requirements = yarnRequirements();

        assertThat(requirements.srNo()).startsWith("SR-");
        assertThat(requirements.poNo()).isEqualTo("PO-TEST");
        assertThat(requirements.exFactory()).isEqualTo(LocalDate.now().plusDays(60));
        assertThat(requirements.materialType()).isEqualTo("YARN");
    }

    // ---------------------------------------------------------------- cutting against it

    @Test
    void takesWhatIsOrderedOffTheBalance() {
        cut(vendorAUid, sharedYarnUid, "80");
        flush();

        PoRequirementLineResponse shared = line(yarnRequirements(), sharedYarnUid);
        assertThat(shared.required()).isEqualByComparingTo("180");
        assertThat(shared.ordered()).isEqualByComparingTo("80");
        assertThat(shared.balance()).isEqualByComparingTo("100");
    }

    @Test
    void countsAnOrderThatHasNotBeenApprovedYet() {
        PurchaseOrderResponse po = cut(vendorAUid, sharedYarnUid, "80");
        flush();

        // not approved, and already off the balance - or the same 80 could be bought twice
        assertThat(po.isApprove()).isFalse();
        assertThat(line(yarnRequirements(), sharedYarnUid).balance()).isEqualByComparingTo("100");

        purchaseOrderService.approve(po.uid());
        flush();

        // approving does not move it again
        assertThat(line(yarnRequirements(), sharedYarnUid).balance()).isEqualByComparingTo("100");
    }

    @Test
    void splitsOneRequirementAcrossSeveralVendors() {
        cut(vendorAUid, sharedYarnUid, "80");
        flush();
        cut(vendorBUid, sharedYarnUid, "60");
        flush();

        PoRequirementLineResponse shared = line(yarnRequirements(), sharedYarnUid);
        assertThat(shared.ordered()).isEqualByComparingTo("140");
        assertThat(shared.balance()).isEqualByComparingTo("40");

        // and the last 40 still fits
        cut(vendorAUid, sharedYarnUid, "40");
        flush();
        assertThat(line(yarnRequirements(), sharedYarnUid).balance()).isEqualByComparingTo("0");
    }

    @Test
    void leavesTheMaterialsAnOrderDidNotCoverAlone() {
        cut(vendorAUid, sharedYarnUid, "80");
        flush();

        // the other yarn was not on that order, so nothing of it is spoken for
        assertThat(line(yarnRequirements(), otherYarnUid).ordered()).isEqualByComparingTo("0");
        assertThat(line(yarnRequirements(), otherYarnUid).balance()).isEqualByComparingTo("50");
    }

    // ---------------------------------------------------------------- what is refused

    @Test
    void refusesMoreThanTheRequirement() {
        assertThatThrownBy(() -> cut(vendorAUid, sharedYarnUid, "181"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("only 180 left to order");
    }

    @Test
    void refusesMoreThanIsLeftAfterAnEarlierOrder() {
        cut(vendorAUid, sharedYarnUid, "150");
        flush();

        assertThatThrownBy(() -> cut(vendorBUid, sharedYarnUid, "31"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("only 30 left to order");
    }

    @Test
    void addsUpTwoLinesOfOneRequestBeforeCheckingThem() {
        // 100 and 100 are each under the 180, but together they are not
        assertThatThrownBy(() -> purchaseOrderService.create(new PurchaseOrderCreateRequest(
                null, null, null, null,
                List.of(item(sharedYarnUid, "100"), item(sharedYarnUid, "100")))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("only 180 left to order");
    }

    @Test
    void refusesAnythingMoreOnceTheWholeRequirementIsOrdered() {
        cut(vendorAUid, sharedYarnUid, "180");
        flush();
        assertThat(line(yarnRequirements(), sharedYarnUid).balance()).isEqualByComparingTo("0");

        // the whole 180 is spoken for, so there is nothing left to cut - on any vendor
        assertThatThrownBy(() -> cut(vendorBUid, sharedYarnUid, "1"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("only 0 left to order");
        assertThatThrownBy(() -> cut(vendorAUid, sharedYarnUid, "0.0001"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("only 0 left to order");
    }

    @Test
    void refusesAMaterialTheOrderDoesNotNeed() {
        String strangerUid = yarn("TestStranger", colourRepository.findAll().getFirst());

        assertThatThrownBy(() -> cut(vendorAUid, strangerUid, "1"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("does not need material");
    }

    @Test
    void refusesAnEndDateBeforeItsStart() {
        assertThatThrownBy(() -> purchaseOrderService.create(new PurchaseOrderCreateRequest(
                null, null, null, null,
                List.of(new PurchaseOrderItemRequest(orderUid, vendorAUid,
                        LocalDate.now().plusDays(10), LocalDate.now().plusDays(5),
                        sharedYarnUid, colourName, null, null, null,
                        new BigDecimal("10"), null, null)))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("deliveryEndDate");
    }

    // ---------------------------------------------------------------- giving it back

    @Test
    void givesTheQuantityBackWhenAnOrderIsDeleted() {
        PurchaseOrderResponse po = cut(vendorAUid, sharedYarnUid, "180");
        flush();
        assertThat(line(yarnRequirements(), sharedYarnUid).balance()).isEqualByComparingTo("0");

        purchaseOrderService.deleteByUid(po.uid());
        flush();

        assertThat(line(yarnRequirements(), sharedYarnUid).balance()).isEqualByComparingTo("180");
    }

    // ---------------------------------------------------------------- the money

    @Test
    void givesTheAmountWithAndWithoutTax() {
        PurchaseOrderResponse po = purchaseOrderService.create(new PurchaseOrderCreateRequest(
                LocalDate.now(), null, null, "first lot",
                List.of(new PurchaseOrderItemRequest(orderUid, vendorAUid, null, null, sharedYarnUid, colourName, null, null, null,
                        new BigDecimal("12"), new BigDecimal("100"), new BigDecimal("18"))))).getFirst();

        assertThat(po.items()).singleElement().satisfies(line -> {
            assertThat(line.amount()).isEqualByComparingTo("1200.00");
            assertThat(line.gstAmount()).isEqualByComparingTo("216.00");
            assertThat(line.totalAmount()).isEqualByComparingTo("1416.00");
        });
        assertThat(po.amount()).isEqualByComparingTo("1200.00");
        assertThat(po.gstAmount()).isEqualByComparingTo("216.00");
        assertThat(po.totalAmount()).isEqualByComparingTo("1416.00");
        // generated, never given
        assertThat(po.poNo()).matches("PO/\\d{4}/\\d{6,}");
    }

    // ---------------------------------------------------------------- the number

    @Test
    void generatesTheNumberWithTheFinancialYearAndASixDigitCount() {
        PurchaseOrderResponse po = cut(vendorAUid, sharedYarnUid, "10");

        // PO/<two years' last digits>/<six digits>, e.g. PO/2627/000001
        assertThat(po.poNo()).matches("PO/\\d{4}/\\d{6,}");
        assertThat(po.poNo()).startsWith("PO/" + expectedFinancialYear() + "/");
    }

    @Test
    void neverGivesTheSameCountTwice() {
        String first = cut(vendorAUid, sharedYarnUid, "10").poNo();
        flush();
        String second = cut(vendorBUid, sharedYarnUid, "10").poNo();
        flush();
        String third = cut(vendorAUid, otherYarnUid, "10").poNo();
        flush();

        assertThat(List.of(first, second, third)).doesNotHaveDuplicates();
        // and they climb, so a count once used is never reached again
        assertThat(countOf(second)).isEqualTo(countOf(first) + 1);
        assertThat(countOf(third)).isEqualTo(countOf(second) + 1);
    }

    @Test
    void growsPastSixDigitsRatherThanRunningOut() {
        // park an order on the last six digit number, the way the millionth would leave things
        PurchaseOrder last = new PurchaseOrder();
        last.setVendor(vendorRepository.findByUid(vendorAUid).orElseThrow());
        last.setPoNo("PO/" + expectedFinancialYear() + "/999999");
        purchaseOrderRepository.saveAndFlush(last);
        flush();

        // the next one is seven digits rather than a refusal or a repeat
        assertThat(cut(vendorAUid, sharedYarnUid, "10").poNo())
                .isEqualTo("PO/" + expectedFinancialYear() + "/1000000");
    }

    @Test
    void doesNotTakeTheNumberFromTheOrdersBuyerPo() {
        PurchaseOrderResponse po = cut(vendorAUid, sharedYarnUid, "10");

        // the buyer's PO is carried through on each line, but is not the order's own number
        assertThat(po.items().getFirst().buyerOrderNo()).isEqualTo("PO-TEST");
        assertThat(po.poNo()).isNotEqualTo("PO-TEST");
    }

    // ---------------------------------------------------------------- the status section

    @Test
    void showsARowPerPurchaseOrderUnderTheRequirements() {
        cut(vendorAUid, sharedYarnUid, "80");
        flush();
        cut(vendorBUid, sharedYarnUid, "60");
        flush();

        List<MaterialStatusResponse> status = statusFor(sharedYarnUid);

        // two vendors, two rows, each with its own order
        assertThat(status).hasSize(2);
        assertThat(status).extracting(MaterialStatusResponse::orderQty)
                .containsExactlyInAnyOrder(new BigDecimal("80.0000"), new BigDecimal("60.0000"));
        assertThat(status).extracting(MaterialStatusResponse::poNo).doesNotHaveDuplicates();
        // the material and what is left read the same on both
        assertThat(status).allSatisfy(row -> {
            assertThat(row.reqdQty()).isEqualByComparingTo("180");
            assertThat(row.orderBalance()).isEqualByComparingTo("40");
            assertThat(row.poApproved()).isFalse();
        });
    }

    @Test
    void showsAMaterialWithNoOrderYetAsOneEmptyRow() {
        List<MaterialStatusResponse> status = statusFor(sharedYarnUid);

        assertThat(status).singleElement().satisfies(row -> {
            assertThat(row.poNo()).isNull();
            assertThat(row.vendor()).isNull();
            assertThat(row.orderQty()).isEqualByComparingTo("0");
            assertThat(row.orderBalance()).isEqualByComparingTo("180");
        });
    }

    @Test
    void saysWhenEachOrderWasCut() {
        purchaseOrderService.create(new PurchaseOrderCreateRequest(
                LocalDate.now().minusDays(3), null, null, null,
                List.of(item(sharedYarnUid, "80"))));
        flush();

        assertThat(statusFor(sharedYarnUid)).singleElement().satisfies(row -> {
            // the date written on the order, and when it was actually cut here
            assertThat(row.poDate()).isEqualTo(LocalDate.now().minusDays(3));
            assertThat(row.poCreatedDate()).isNotNull();
            assertThat(row.poCreatedDate().toLocalDate()).isEqualTo(LocalDate.now());
        });
    }

    @Test
    void stillSaysWhenAnOrderWasCutWithNoDateOnIt() {
        cut(vendorAUid, sharedYarnUid, "80");
        flush();

        assertThat(statusFor(sharedYarnUid)).singleElement().satisfies(row -> {
            // nobody filled the date in, so only the one we record is there
            assertThat(row.poDate()).isNull();
            assertThat(row.poCreatedDate()).isNotNull();
        });
    }

    @Test
    void marksTheRowOfAnOrderThatHasBeenApproved() {
        PurchaseOrderResponse po = cut(vendorAUid, sharedYarnUid, "80");
        purchaseOrderService.approve(po.uid());
        flush();

        assertThat(statusFor(sharedYarnUid)).singleElement()
                .satisfies(row -> assertThat(row.poApproved()).isTrue());
    }

    // ---------------------------------------------------------------- helpers

    private List<MaterialStatusResponse> statusFor(String materialUid) {
        return materialRequirementService.getByOrderUid(orderUid).materialStatus().stream()
                .filter(row -> row.materialUid().equals(materialUid))
                .toList();
    }

    /** The six digit count at the end of a generated number. */
    private static int countOf(String poNo) {
        return Integer.parseInt(poNo.substring(poNo.lastIndexOf('/') + 1));
    }

    private static String expectedFinancialYear() {
        LocalDate today = LocalDate.now();
        int start = today.getMonthValue() >= 4 ? today.getYear() : today.getYear() - 1;
        return "%02d%02d".formatted(start % 100, (start + 1) % 100);
    }

    private PoRequirementResponse yarnRequirements() {
        return purchaseOrderService.getRequirements(orderUid, "YARN");
    }

    private static PoRequirementLineResponse line(PoRequirementResponse requirements, String materialUid) {
        return requirements.items().stream()
                .filter(l -> l.materialUid().equals(materialUid))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no requirement row for " + materialUid));
    }

    private PurchaseOrderResponse cut(String vendorUid, String materialUid, String qty) {
        return purchaseOrderService.create(new PurchaseOrderCreateRequest(
                null, null, null, null,
                List.of(item(vendorUid, materialUid, qty)))).getFirst();
    }

    private PurchaseOrderItemRequest item(String materialUid, String qty) {
        return item(vendorAUid, materialUid, qty);
    }

    private PurchaseOrderItemRequest item(String vendorUid, String materialUid, String qty) {
        // the colour comes from the yarn master, and no unit was set, so the requirement row has
        // that colour and no unit - both have to be sent back exactly as they came
        return new PurchaseOrderItemRequest(orderUid, vendorUid, null, null, materialUid, colourName, null, null, null,
                new BigDecimal(qty), null, null);
    }

    private String yarn(String name, ColourMaster colour) {
        YarnMaster yarn = new YarnMaster();
        yarn.setYarnName(name + "-" + System.nanoTime());
        yarn.setColour(colour);
        return yarnRepository.save(yarn).getUid();
    }

    private String sku(String prefix) {
        SKUMaster sku = new SKUMaster();
        sku.setStyleName("Test Rug");
        sku.setItemCode(prefix);
        return skuRepository.save(sku).getUid();
    }

    private String vendor(String prefix) {
        VendorMaster vendor = new VendorMaster();
        vendor.setSupplierName(prefix + "-" + System.nanoTime());
        vendor.setCode(prefix + "-" + System.nanoTime());
        return vendorRepository.save(vendor).getUid();
    }

    /** A BOM of type A for the SKU, approved, with one or two yarn lines. */
    private void approvedBom(String skuUid, String yarnUid, String qty, String secondYarnUid) {
        List<BomYarnRequest> yarns = secondYarnUid == null
                ? List.of(new BomYarnRequest(yarnUid, new BigDecimal(qty), null, null, null, null, null, null))
                : List.of(new BomYarnRequest(yarnUid, new BigDecimal(qty), null, null, null, null, null, null),
                          new BomYarnRequest(secondYarnUid, new BigDecimal("0.5"), null, null, null, null, null, null));
        var bom = bomService.create(new BomCreateRequest(skuUid, "A", null, yarns, null, null));
        bomService.approve(bom.uid());
    }

    /** Pushes everything to the database and empties the session, so the next read reloads. */
    private void flush() {
        em.flush();
        em.clear();
    }

    /** Keeps the ten-argument SR order request out of the tests that do not care about it. */
    private record SROrderCreateRequestFixture(String buyerUid, String skuOneUid, String skuTwoUid) {
        D.A.P.ERP.payload.request.SROrderCreateRequest build() {
            return new D.A.P.ERP.payload.request.SROrderCreateRequest(
                    buyerUid, null, "PO-TEST", LocalDate.now(), LocalDate.now().plusDays(90),
                    LocalDate.now().plusDays(60), null, null, null,
                    List.of(new OrderedItemRequest(skuOneUid, new BigDecimal("100"), null, null,
                                    null, null, null, null),
                            new OrderedItemRequest(skuTwoUid, new BigDecimal("100"), null, null,
                                    null, null, null, null)));
        }
    }
}
