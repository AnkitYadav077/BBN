package D.A.P.ERP.service;

import D.A.P.ERP.entity.BuyerMaster;
import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.CurrencyMaster;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.VendorMaster;
import D.A.P.ERP.entity.YarnMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.payload.request.BomCreateRequest;
import D.A.P.ERP.payload.request.BomYarnRequest;
import D.A.P.ERP.payload.request.OrderedItemRequest;
import D.A.P.ERP.payload.request.PurchaseOrderCreateRequest;
import D.A.P.ERP.payload.request.PurchaseOrderItemRequest;
import D.A.P.ERP.payload.request.SROrderCreateRequest;
import D.A.P.ERP.payload.response.PurchaseOrderItemResponse;
import D.A.P.ERP.payload.response.PurchaseOrderResponse;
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
 * Cutting one purchase order that covers several SR orders at once.
 * <p>
 * One save is one purchase order number, whether the buyer worked through a single SR order or
 * three of them before saving. That is the whole point of this: a screen that lets lines pile up
 * across SR orders and then writes them as one order to one supplier.
 * <p>
 * The fixture is one SKU needing 1.5 Kg of a yarn a piece, on two SR orders - 100 pieces on the
 * first, so 150 Kg, and 200 on the second, so 300 Kg.
 */
@SpringBootTest
@Transactional
class PurchaseOrderBulkTest {

    @Autowired PurchaseOrderService purchaseOrderService;
    @Autowired BomService bomService;
    @Autowired SROrderService srOrderService;
    @Autowired SKUMasterRepository skuRepository;
    @Autowired YarnMasterRepository yarnRepository;
    @Autowired ColourMasterRepository colourRepository;
    @Autowired BuyerMasterRepository buyerRepository;
    @Autowired CurrencyMasterRepository currencyRepository;
    @Autowired VendorMasterRepository vendorRepository;
    @Autowired EntityManager em;

    private String yarnUid;
    private String colourName;
    private String srOneUid;
    private String srTwoUid;
    private String vendorUid;
    private String otherVendorUid;

    @BeforeEach
    void fixtures() {
        long stamp = System.nanoTime();

        ColourMaster colour = new ColourMaster();
        colour.setColourName("TestBlack-" + stamp);
        colourName = colourRepository.save(colour).getColourName();

        YarnMaster yarn = new YarnMaster();
        yarn.setYarnName("TestJute-" + stamp);
        yarn.setColour(colour);
        yarnUid = yarnRepository.save(yarn).getUid();

        SKUMaster sku = new SKUMaster();
        sku.setStyleName("Test Rug");
        sku.setItemCode("BULK-" + stamp);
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
        vendor.setSupplierName("TestSupplier-" + stamp);
        vendorUid = vendorRepository.save(vendor).getUid();

        VendorMaster other = new VendorMaster();
        other.setSupplierName("TestOtherSupplier-" + stamp);
        otherVendorUid = vendorRepository.save(other).getUid();

        var bom = bomService.create(new BomCreateRequest(skuUid, "A", null,
                List.of(new BomYarnRequest(yarnUid, new BigDecimal("1.5"), null, null, null,
                        null, null, null)),
                null, null));
        bomService.approve(bom.uid());

        srOneUid = srOrder(buyerUid, skuUid, "100");
        srTwoUid = srOrder(buyerUid, skuUid, "200");
        flush();
    }

    // ---------------------------------------------------------------- one save, one number

    @Test
    void putsEverySrOrderOfOneSaveUnderOneNumber() {
        PurchaseOrderResponse po = cut(
                line(srOneUid, "80"),
                line(srTwoUid, "100"));

        // one number for the save, whatever it covered
        assertThat(po.poNo()).matches("PO/\\d{4}/\\d{6,}");
        assertThat(po.srNos()).hasSize(2);
        // and each line says which SR order it is buying for
        assertThat(po.items()).extracting(PurchaseOrderItemResponse::srUid)
                .containsExactly(srOneUid, srTwoUid);
    }

    @Test
    void takesEachLineOffItsOwnSrOrdersBalance() {
        cut(line(srOneUid, "80"), line(srTwoUid, "100"));
        flush();

        // 150 required on the first, 300 on the second, and neither touched the other
        assertThat(balance(srOneUid)).isEqualByComparingTo("70");
        assertThat(balance(srTwoUid)).isEqualByComparingTo("200");
    }

    @Test
    void stillGivesOneNumberPerSaveWhenTheyAreCutOneByOne() {
        String first = cut(line(srOneUid, "80")).poNo();
        flush();
        String second = cut(line(srTwoUid, "100")).poNo();
        flush();

        // two saves, two numbers - the old way still works
        assertThat(first).isNotEqualTo(second);
        assertThat(balance(srOneUid)).isEqualByComparingTo("70");
        assertThat(balance(srTwoUid)).isEqualByComparingTo("200");
    }

    @Test
    void addsUpTwoLinesForTheSameSrOrderAndMaterial() {
        cut(line(srOneUid, "50"), line(srOneUid, "60"));
        flush();

        assertThat(balance(srOneUid)).isEqualByComparingTo("40");
    }

    // ---------------------------------------------------------------- several suppliers

    @Test
    void writesOneOrderPerSupplierInASingleSave() {
        List<PurchaseOrderResponse> orders = cutAll(
                line(srOneUid, vendorUid, "80"),
                line(srTwoUid, vendorUid, "100"),
                line(srOneUid, otherVendorUid, "70"));

        // two suppliers named, so two orders with two numbers
        assertThat(orders).hasSize(2);
        assertThat(orders).extracting(PurchaseOrderResponse::poNo).doesNotHaveDuplicates();
        assertThat(orders).extracting(PurchaseOrderResponse::vendorUid)
                .containsExactly(vendorUid, otherVendorUid);
        // the first supplier's order carries both of its SR orders, the second's carries one
        assertThat(orders.get(0).srNos()).containsExactly("SR-1", "SR-2");
        assertThat(orders.get(1).srNos()).containsExactly("SR-1");
    }

    @Test
    void writesOneOrderWhenEveryLineNamesTheSameSupplier() {
        assertThat(cutAll(line(srOneUid, vendorUid, "80"), line(srTwoUid, vendorUid, "100")))
                .hasSize(1);
    }

    @Test
    void addsUpBothSuppliersAgainstTheOneBalance() {
        // 150 is all SR-1 needs, and 80 + 71 is more - split between suppliers or not
        assertThatThrownBy(() -> cutAll(
                line(srOneUid, vendorUid, "80"),
                line(srOneUid, otherVendorUid, "71")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("only 150 left to order");
    }

    @Test
    void writesNeitherOrderWhenOneSupplierIsOverOrdered() {
        assertThatThrownBy(() -> cutAll(
                line(srOneUid, vendorUid, "80"),
                line(srTwoUid, otherVendorUid, "301")))
                .isInstanceOf(BadRequestException.class);
        flush();

        // the first supplier's lines were fine and still went nowhere
        assertThat(balance(srOneUid)).isEqualByComparingTo("150");
        assertThat(balance(srTwoUid)).isEqualByComparingTo("300");
    }

    @Test
    void givesEachSupplierItsOwnDeliveryWindow() {
        List<PurchaseOrderResponse> orders = cutAll(
                dated(srOneUid, vendorUid, "80", LocalDate.now().plusDays(10), LocalDate.now().plusDays(15)),
                dated(srOneUid, otherVendorUid, "70", LocalDate.now().plusDays(30), LocalDate.now().plusDays(40)));

        assertThat(orders.get(0).deliveryStartDate()).isEqualTo(LocalDate.now().plusDays(10));
        assertThat(orders.get(0).deliveryEndDate()).isEqualTo(LocalDate.now().plusDays(15));
        assertThat(orders.get(1).deliveryStartDate()).isEqualTo(LocalDate.now().plusDays(30));
        assertThat(orders.get(1).deliveryEndDate()).isEqualTo(LocalDate.now().plusDays(40));
    }

    @Test
    void refusesTwoDeliveryWindowsForTheOneSupplier() {
        // both lines go to the same supplier, so there is no way to honour two windows
        assertThatThrownBy(() -> cutAll(
                dated(srOneUid, vendorUid, "80", LocalDate.now().plusDays(10), LocalDate.now().plusDays(15)),
                dated(srTwoUid, vendorUid, "100", LocalDate.now().plusDays(30), LocalDate.now().plusDays(40))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("same deliveryStartDate and deliveryEndDate");
    }

    // ---------------------------------------------------------------- what is refused

    @Test
    void refusesTheWholeSaveWhenOneSrOrderIsOverOrdered() {
        // the first is fine, the second asks for more than it needs
        assertThatThrownBy(() -> cut(line(srOneUid, "80"), line(srTwoUid, "301")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("only 300 left to order");
        flush();

        // and the line that was fine did not go in either
        assertThat(balance(srOneUid)).isEqualByComparingTo("150");
        assertThat(balance(srTwoUid)).isEqualByComparingTo("300");
    }

    @Test
    void namesTheSrOrderThatWasOverOrdered() {
        assertThatThrownBy(() -> cut(line(srOneUid, "151")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("on SR-");
    }

    @Test
    void doesNotLetOneSrOrdersBalanceCoverAnother() {
        // 150 is the whole of the first, and the second has plenty left - but they are separate
        assertThatThrownBy(() -> cut(line(srOneUid, "151"), line(srTwoUid, "10")))
                .isInstanceOf(BadRequestException.class);
    }

    // ---------------------------------------------------------------- reading it back

    @Test
    void findsTheOneOrderFromEitherSrOrder() {
        String poNo = cut(line(srOneUid, "80"), line(srTwoUid, "100")).poNo();
        flush();

        assertThat(purchaseOrderService.getBySrOrderUid(srOneUid))
                .extracting(PurchaseOrderResponse::poNo).containsExactly(poNo);
        assertThat(purchaseOrderService.getBySrOrderUid(srTwoUid))
                .extracting(PurchaseOrderResponse::poNo).containsExactly(poNo);
    }

    @Test
    void givesTheQuantitiesBackToBothSrOrdersWhenTheOrderIsDeleted() {
        PurchaseOrderResponse po = cut(line(srOneUid, "80"), line(srTwoUid, "100"));
        flush();

        purchaseOrderService.deleteByUid(po.uid());
        flush();

        assertThat(balance(srOneUid)).isEqualByComparingTo("150");
        assertThat(balance(srTwoUid)).isEqualByComparingTo("300");
    }

    // ---------------------------------------------------------------- helpers

    /** One supplier, so one order - the tests above all use a single supplier. */
    private PurchaseOrderResponse cut(PurchaseOrderItemRequest... lines) {
        return cutAll(lines).getFirst();
    }

    /** Every order the save wrote, which is one per supplier its lines named. */
    private List<PurchaseOrderResponse> cutAll(PurchaseOrderItemRequest... lines) {
        return purchaseOrderService.create(new PurchaseOrderCreateRequest(
                null, null, null, null, List.of(lines)));
    }

    private PurchaseOrderItemRequest line(String srOrderUid, String vendor, String qty) {
        return new PurchaseOrderItemRequest(srOrderUid, vendor, null, null, yarnUid, colourName,
                null, null, null, new BigDecimal(qty), null, null);
    }

    private PurchaseOrderItemRequest dated(String srOrderUid, String vendor, String qty,
                                           LocalDate start, LocalDate end) {
        return new PurchaseOrderItemRequest(srOrderUid, vendor, start, end, yarnUid, colourName,
                null, null, null, new BigDecimal(qty), null, null);
    }

    private PurchaseOrderItemRequest line(String srOrderUid, String qty) {
        // the yarn carries its own colour and no unit, so that is what the requirement row says
        return new PurchaseOrderItemRequest(srOrderUid, vendorUid, null, null, yarnUid, colourName, null, null, null,
                new BigDecimal(qty), null, null);
    }

    private BigDecimal balance(String srOrderUid) {
        return purchaseOrderService.getRequirements(srOrderUid, "YARN").items().getFirst().balance();
    }

    private String srOrder(String buyerUid, String skuUid, String qty) {
        var order = srOrderService.create(new SROrderCreateRequest(
                buyerUid, null, "PO-BULK", LocalDate.now(), LocalDate.now().plusDays(90),
                LocalDate.now().plusDays(60), null, null, null,
                List.of(new OrderedItemRequest(skuUid, new BigDecimal(qty), null, null, null,
                        null, null, null))));
        srOrderService.approve(order.uid());
        return order.uid();
    }

    private void flush() {
        em.flush();
        em.clear();
    }
}
