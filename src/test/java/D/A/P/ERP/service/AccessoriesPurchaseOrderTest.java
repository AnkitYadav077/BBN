package D.A.P.ERP.service;

import D.A.P.ERP.entity.AccessoriesMaster;
import D.A.P.ERP.entity.BuyerMaster;
import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.CurrencyMaster;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.entity.VendorMaster;
import D.A.P.ERP.entity.YarnMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.payload.request.BomAccessoryRequest;
import D.A.P.ERP.payload.request.BomCreateRequest;
import D.A.P.ERP.payload.request.BomYarnRequest;
import D.A.P.ERP.payload.request.OrderedItemRequest;
import D.A.P.ERP.payload.request.PurchaseOrderCreateRequest;
import D.A.P.ERP.payload.request.PurchaseOrderItemRequest;
import D.A.P.ERP.payload.request.SROrderCreateRequest;
import D.A.P.ERP.payload.response.PoRequirementLineResponse;
import D.A.P.ERP.payload.response.PoRequirementResponse;
import D.A.P.ERP.payload.response.PurchaseOrderResponse;
import D.A.P.ERP.payload.response.SROrderResponse;
import D.A.P.ERP.repo.AccessoriesMasterRepository;
import D.A.P.ERP.repo.BuyerMasterRepository;
import D.A.P.ERP.repo.ColourMasterRepository;
import D.A.P.ERP.repo.CurrencyMasterRepository;
import D.A.P.ERP.repo.SKUMasterRepository;
import D.A.P.ERP.repo.SizeMasterRepository;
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
 * Buying accessories, which goes through the same API as yarn with a different
 * {@code materialType}.
 * <p>
 * Worth proving rather than assuming. The purchase order tables were built to hold all three
 * kinds of material from the start, and nothing was written for accessories in particular - so
 * either it already works or it has never worked, and only running it says which.
 * <p>
 * The fixture is one SKU on an order of 100, with a carton at 0.5 a piece and 5% waste, so the
 * requirement is 52.5, and a yarn beside it to show the two do not mix.
 */
@SpringBootTest
@Transactional
class AccessoriesPurchaseOrderTest {

    @Autowired PurchaseOrderService purchaseOrderService;
    @Autowired BomService bomService;
    @Autowired SROrderService srOrderService;
    @Autowired SKUMasterRepository skuRepository;
    @Autowired YarnMasterRepository yarnRepository;
    @Autowired AccessoriesMasterRepository accessoriesRepository;
    @Autowired SizeMasterRepository sizeRepository;
    @Autowired UnitMasterRepository unitRepository;
    @Autowired ColourMasterRepository colourRepository;
    @Autowired BuyerMasterRepository buyerRepository;
    @Autowired CurrencyMasterRepository currencyRepository;
    @Autowired VendorMasterRepository vendorRepository;
    @Autowired EntityManager em;

    private String cartonUid;
    private String yarnUid;
    private String sizeName;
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
        size.setSizeName("TestBox-" + stamp);
        size.setUnit(unit);
        sizeName = sizeRepository.save(size).getSizeName();

        AccessoriesMaster carton = new AccessoriesMaster();
        carton.setAccessoriesName("TestCarton-" + stamp);
        carton.setSize(size);
        carton.setUnit(unit);
        cartonUid = accessoriesRepository.save(carton).getUid();

        ColourMaster colour = new ColourMaster();
        colour.setColourName("TestIvory-" + stamp);
        YarnMaster yarn = new YarnMaster();
        yarn.setYarnName("TestYarn-" + stamp);
        yarn.setColour(colourRepository.save(colour));
        yarnUid = yarnRepository.save(yarn).getUid();

        SKUMaster sku = new SKUMaster();
        sku.setStyleName("Test Cushion");
        sku.setItemCode("ACC-TEST-" + stamp);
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
        vendor.setSupplierName("TestPackaging-" + stamp);
        vendorUid = vendorRepository.save(vendor).getUid();

        // one BOM with both kinds of line, so the two can be told apart below
        var bom = bomService.create(new BomCreateRequest(skuUid, "A", null,
                List.of(new BomYarnRequest(yarnUid, new BigDecimal("1.5"), null, null, null, null,
                        null, null)),
                null,
                List.of(new BomAccessoryRequest(cartonUid, new BigDecimal("0.5"),
                        new BigDecimal("5"), null, null))));
        bomService.approve(bom.uid());

        SROrderResponse order = srOrderService.create(new SROrderCreateRequest(
                buyerUid, null, "PO-ACC", LocalDate.now(), LocalDate.now().plusDays(90),
                LocalDate.now().plusDays(60), null, null, null,
                List.of(new OrderedItemRequest(skuUid, new BigDecimal("100"), null, null, null,
                        null, null, null))));
        orderUid = order.uid();
        srOrderService.approve(orderUid);
        flush();
    }

    // ---------------------------------------------------------------- what is needed

    @Test
    void worksOutWhatAccessoriesTheOrderNeeds() {
        PoRequirementResponse requirements = requirements("ACCESSORIES");

        assertThat(requirements.materialType()).isEqualTo("ACCESSORIES");
        assertThat(requirements.items()).singleElement().satisfies(line -> {
            assertThat(line.materialUid()).isEqualTo(cartonUid);
            assertThat(line.materialType()).isEqualTo("ACCESSORIES");
            // 0.5 a piece x 100 x 1.05 for the waste
            assertThat(line.required()).isEqualByComparingTo("52.5");
            assertThat(line.ordered()).isEqualByComparingTo("0");
            assertThat(line.balance()).isEqualByComparingTo("52.5");
            // an accessory has a size and a unit but no colour of its own
            assertThat(line.size()).isEqualTo(sizeName);
            assertThat(line.unit()).isEqualTo(unitName);
            assertThat(line.colour()).isNull();
        });
    }

    @Test
    void keepsAccessoriesAndYarnApart() {
        assertThat(requirements("ACCESSORIES").items())
                .extracting(PoRequirementLineResponse::materialUid)
                .containsExactly(cartonUid);
        assertThat(requirements("YARN").items())
                .extracting(PoRequirementLineResponse::materialUid)
                .containsExactly(yarnUid);
    }

    // ---------------------------------------------------------------- cutting against it

    @Test
    void cutsAPurchaseOrderForAnAccessory() {
        PurchaseOrderResponse po = cut("30");

        assertThat(po.items()).singleElement().satisfies(line -> {
            assertThat(line.materialType()).isEqualTo("ACCESSORIES");
            assertThat(line.materialUid()).isEqualTo(cartonUid);
            assertThat(line.qty()).isEqualByComparingTo("30");
        });
        assertThat(po.poNo()).matches("PO/\\d{4}/\\d{6,}");
        flush();

        assertThat(accessoryLine().balance()).isEqualByComparingTo("22.5");
    }

    @Test
    void refusesMoreAccessoriesThanAreNeeded() {
        assertThatThrownBy(() -> cut("53"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("only 52.5 left to order");
    }

    @Test
    void refusesAnythingMoreOnceTheAccessoryIsFullyOrdered() {
        cut("52.5");
        flush();
        assertThat(accessoryLine().balance()).isEqualByComparingTo("0");

        assertThatThrownBy(() -> cut("1"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("only 0 left to order");
    }

    @Test
    void givesTheAccessoryBackWhenItsOrderIsDeleted() {
        PurchaseOrderResponse po = cut("52.5");
        flush();

        purchaseOrderService.deleteByUid(po.uid());
        flush();

        assertThat(accessoryLine().balance()).isEqualByComparingTo("52.5");
    }

    @Test
    void doesNotTouchTheYarnBalanceWhenAnAccessoryIsOrdered() {
        cut("30");
        flush();

        // the yarn was never on that order, so nothing of it is spoken for
        assertThat(requirements("YARN").items().getFirst().ordered()).isEqualByComparingTo("0");
        assertThat(requirements("YARN").items().getFirst().balance()).isEqualByComparingTo("150");
    }

    // ---------------------------------------------------------------- job work or purchase

    @Test
    void leavesSubItemTypeEmptyOnAnAccessoryLine() {
        assertThat(cut("30").items()).singleElement()
                .satisfies(line -> assertThat(line.subItemType()).isNull());
    }

    @Test
    void refusesSubItemTypeOnSomethingThatIsNotASubItem() {
        // the question does not arise for an accessory, so saying something about it is a mistake
        assertThatThrownBy(() -> purchaseOrderService.create(new PurchaseOrderCreateRequest(
                orderUid, vendorUid, null, null, null, null, null, null,
                List.of(new PurchaseOrderItemRequest(cartonUid, null, unitName, null, "PURCHASE",
                        new BigDecimal("30"), null, null)))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("subItemType is only for a sub item");
    }

    // ---------------------------------------------------------------- helpers

    private PoRequirementResponse requirements(String materialType) {
        return purchaseOrderService.getRequirements(orderUid, materialType);
    }

    private PoRequirementLineResponse accessoryLine() {
        return requirements("ACCESSORIES").items().getFirst();
    }

    private PurchaseOrderResponse cut(String qty) {
        // an accessory has no colour, so none is sent - exactly as the requirements call gave it
        return purchaseOrderService.create(new PurchaseOrderCreateRequest(
                orderUid, vendorUid, null, null, null, null, null, null,
                List.of(new PurchaseOrderItemRequest(cartonUid, null, unitName, null, null,
                        new BigDecimal(qty), null, null))));
    }

    private void flush() {
        em.flush();
        em.clear();
    }
}
