package D.A.P.ERP.service;

import D.A.P.ERP.entity.CurrencyMaster;
import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.payload.request.BuyerMasterCreateRequest;
import D.A.P.ERP.payload.request.PlantUnitMasterRequest;
import D.A.P.ERP.payload.request.SizeMasterCreateRequest;
import D.A.P.ERP.payload.response.BuyerMasterResponse;
import D.A.P.ERP.payload.response.PlantUnitMasterResponse;
import D.A.P.ERP.payload.response.SizeMasterResponse;
import D.A.P.ERP.repo.CurrencyMasterRepository;
import D.A.P.ERP.repo.UnitMasterRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Three changes asked for across three masters: fractional sizes, a buyer that can be saved
 * before it has a code, and an address on a plant unit.
 * <p>
 * Each test rolls back, so nothing is left behind.
 */
@SpringBootTest
@Transactional
class MasterFieldsTest {

    @Autowired SizeMasterService sizeMasterService;
    @Autowired BuyerMasterService buyerMasterService;
    @Autowired PlantUnitMasterService plantUnitMasterService;
    @Autowired UnitMasterRepository unitRepository;
    @Autowired CurrencyMasterRepository currencyRepository;
    @Autowired EntityManager em;

    private String unitUid;
    private String currencyUid;

    @BeforeEach
    void fixtures() {
        UnitMaster unit = new UnitMaster();
        unit.setUnitName("TestCm-" + System.nanoTime());
        unitUid = unitRepository.save(unit).getUid();

        CurrencyMaster currency = new CurrencyMaster();
        currency.setCurrencyCode(Long.toString(System.nanoTime() % 46656, 36).toUpperCase());
        currency.setCurrencyName("TestCurrency-" + System.nanoTime());
        currencyUid = currencyRepository.save(currency).getUid();

        em.flush();
        em.clear();
    }

    // ---------------------------------------------------------------- sizes with decimals

    @Test
    void keepsTheDecimalsOnLengthWidthAndHeight() {
        SizeMasterResponse size = sizeMasterService.create(new SizeMasterCreateRequest(
                unitUid, "TestSize-" + System.nanoTime(),
                new BigDecimal("3.45"), new BigDecimal("3.5"), new BigDecimal("0.125"),
                false, null, null, null));

        // three decimal places are stored, so 3.45 and 3.5 both survive the round trip
        assertThat(size.length()).isEqualByComparingTo("3.45");
        assertThat(size.width()).isEqualByComparingTo("3.5");
        assertThat(size.height()).isEqualByComparingTo("0.125");
    }

    // ---------------------------------------------------------------- a buyer without a code

    @Test
    void savesABuyerThatHasNoCodeYet() {
        BuyerMasterResponse buyer = buyer(null);

        assertThat(buyer.buyerCode()).isNull();
    }

    @Test
    void savesTwoBuyersWithNoCodeWithoutThemClashing() {
        buyer(null);
        em.flush();

        // two buyers waiting to be coded are two buyers, not the same one twice
        assertThat(buyer(null).buyerCode()).isNull();
    }

    @Test
    void stillRefusesACodeAnotherBuyerAlreadyHas() {
        String code = "TBC-" + System.nanoTime();
        buyer(code);
        em.flush();

        assertThatThrownBy(() -> buyer(code))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("buyerCode");
    }

    // ---------------------------------------------------------------- a plant unit's address

    @Test
    void savesThePlantUnitsAddress() {
        PlantUnitMasterResponse unit = plantUnitMasterService.create(new PlantUnitMasterRequest(
                "TestUnit-" + System.nanoTime(), "Plot 14, Industrial Area", "Phase II",
                "Panipat", "132103", "Haryana"));

        assertThat(unit.addressLine1()).isEqualTo("Plot 14, Industrial Area");
        assertThat(unit.addressLine2()).isEqualTo("Phase II");
        assertThat(unit.city()).isEqualTo("Panipat");
        assertThat(unit.pinCode()).isEqualTo("132103");
        assertThat(unit.state()).isEqualTo("Haryana");
    }

    @Test
    void leavesThePlantUnitsAddressEmptyWhenNoneIsGiven() {
        PlantUnitMasterResponse unit = plantUnitMasterService.create(new PlantUnitMasterRequest(
                "TestUnit-" + System.nanoTime(), null, null, null, null, null));

        assertThat(unit.addressLine1()).isNull();
        assertThat(unit.pinCode()).isNull();
    }

    @Test
    void changesThePlantUnitsAddressWithoutTouchingItsName() {
        String name = "TestUnit-" + System.nanoTime();
        PlantUnitMasterResponse created = plantUnitMasterService.create(
                new PlantUnitMasterRequest(name, "Old Road", null, "Panipat", "132103", "Haryana"));
        em.flush();
        em.clear();

        // the name is unchanged, which used to make the whole update a no-op
        PlantUnitMasterResponse updated = plantUnitMasterService.updateByUid(created.uid(),
                new PlantUnitMasterRequest(name, "New Road", null, null, null, null));

        assertThat(updated.addressLine1()).isEqualTo("New Road");
        assertThat(updated.plantUnitName()).isEqualTo(name);
        // what was not sent is left alone rather than cleared
        assertThat(updated.city()).isEqualTo("Panipat");
        assertThat(updated.pinCode()).isEqualTo("132103");
    }

    // ---------------------------------------------------------------- helper

    private BuyerMasterResponse buyer(String code) {
        return buyerMasterService.create(new BuyerMasterCreateRequest(
                "TestBuyer-" + System.nanoTime(), code,
                null, null, null, null, null,   // address, city, state, postalCode, deliveryAddress
                "IN",                           // country
                null, null, null, null, null, null, null, null, null,
                currencyUid));
    }
}
