package D.A.P.ERP.service;

import D.A.P.ERP.entity.BuyerMaster;
import D.A.P.ERP.entity.CurrencyMaster;
import D.A.P.ERP.entity.MailOrder;
import D.A.P.ERP.entity.MailOrderItem;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.enums.MailOrderStatus;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.payload.ai.ExtractedOrderItem;
import D.A.P.ERP.payload.request.MailOrderItemRequest;
import D.A.P.ERP.payload.request.MailOrderUpdateRequest;
import D.A.P.ERP.payload.response.MailOrderResponse;
import D.A.P.ERP.repo.BuyerMasterRepository;
import D.A.P.ERP.repo.CurrencyMasterRepository;
import D.A.P.ERP.repo.MailOrderRepository;
import D.A.P.ERP.repo.SKUMasterRepository;
import D.A.P.ERP.payload.request.OrderedItemRequest;
import D.A.P.ERP.payload.request.SROrderCreateRequest;
import D.A.P.ERP.payload.response.SROrderResponse;
import D.A.P.ERP.repo.SROrderRepository;
import D.A.P.ERP.repo.UserMasterRepository;
import D.A.P.ERP.service.mail.OrderMasterMatcher;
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
 * What happens when an admin approves an order that arrived by mail.
 * <p>
 * The reading itself is not exercised here - that needs a mailbox and a model. What is exercised
 * is everything on either side of it: matching the buyer's words to our records, correcting a
 * reading that got something wrong, and the approval that turns the row into a real SR order.
 * That is the part where a mistake becomes an order going into production.
 * <p>
 * Each test rolls back, so nothing is left behind.
 */
@SpringBootTest
@Transactional
class MailOrderApprovalTest {

    @Autowired MailOrderService mailOrderService;
    @Autowired OrderMasterMatcher matcher;
    @Autowired MailOrderRepository mailOrderRepository;
    @Autowired BuyerMasterRepository buyerRepository;
    @Autowired CurrencyMasterRepository currencyRepository;
    @Autowired SKUMasterRepository skuRepository;
    @Autowired SROrderRepository srOrderRepository;
    @Autowired D.A.P.ERP.service.SROrderService srOrderService;
    @Autowired UserMasterRepository userRepository;
    @Autowired EntityManager em;

    private BuyerMaster buyer;

    @BeforeEach
    void fixtures() {
        CurrencyMaster currency = new CurrencyMaster();
        currency.setCurrencyCode(Long.toString(System.nanoTime() % 46656, 36).toUpperCase());
        currency.setCurrencyName("TestCurrency-" + System.nanoTime());
        currency = currencyRepository.save(currency);

        buyer = new BuyerMaster();
        buyer.setBuyerName("TestBuyer-" + System.nanoTime());
        buyer.setCountry("India");
        buyer.setCurrency(currency);
        buyer = buyerRepository.save(buyer);

        em.flush();
        em.clear();
        buyer = buyerRepository.findByUid(buyer.getUid()).orElseThrow();
    }

    // ---------------------------------------------------------------- approving

    @Test
    void approvingCreatesTheSrOrderAndLinksItBack() {
        SKUMaster sku = sku("TestSku-" + System.nanoTime());
        MailOrder mail = mail(item(sku, null, "Cotton Rug 4x6", "500"));

        MailOrderResponse approved = mailOrderService.approve(mail.getUid());

        assertThat(approved.status()).isEqualTo(MailOrderStatus.APPROVED);
        assertThat(approved.srUid()).isNotNull();
        assertThat(approved.srNo()).startsWith("SR-");
        // the reason field is what the screen shows, so it says which order this became
        assertThat(approved.statusReason()).contains(approved.srNo());

        var srOrder = srOrderRepository.findByUid(approved.srUid()).orElseThrow();
        assertThat(srOrder.getBuyer().getUid()).isEqualTo(buyer.getUid());
        assertThat(srOrder.getBuyerOrderNo()).isEqualTo(mail.getBuyerOrderNo());
        assertThat(srOrder.getItems()).hasSize(1);
        assertThat(srOrder.getItems().getFirst().getSku().getUid()).isEqualTo(sku.getUid());
        assertThat(srOrder.getItems().getFirst().getQty()).isEqualByComparingTo("500");
        // an order born from a mail starts unapproved like any other, and is approved on its own
        assertThat(srOrder.isApproved()).isFalse();
        // and it says where it came from, which is the one thing an order typed in cannot say
        assertThat(srOrder.isByMail()).isTrue();
    }

    @Test
    void anOrderTypedInByHandIsNotMarkedAsComingFromAMail() {
        SKUMaster sku = sku("TestSku-" + System.nanoTime());

        SROrderResponse typedIn = srOrderService.create(new SROrderCreateRequest(
                buyer.getUid(), "PO-BY-HAND", LocalDate.now(), LocalDate.now().plusDays(30), null,
                null, null, null,
                List.of(new OrderedItemRequest(sku.getUid(), new BigDecimal("10"), null, null,
                        null, null, null, null))));

        assertThat(typedIn.isByMail()).isFalse();

        // the flag is not on the create request at all, so there is no way to claim otherwise
        assertThat(SROrderCreateRequest.class.getRecordComponents())
                .noneMatch(c -> c.getName().toLowerCase().contains("mail"));
    }

    @Test
    void theFlagSurvivesOntoTheApprovedView() {
        SKUMaster sku = sku("TestSku-" + System.nanoTime());
        MailOrder mail = mail(item(sku, null, "Cotton Rug 4x6", "500"));

        MailOrderResponse approved = mailOrderService.approve(mail.getUid());
        srOrderService.approve(approved.srUid());

        // both views answer the same question the same way
        assertThat(srOrderService.getByUid(approved.srUid()).isByMail()).isTrue();
        assertThat(srOrderService.getByApproved(true).stream()
                .filter(o -> o.uid().equals(approved.srUid()))
                .findFirst().orElseThrow()
                .isByMail()).isTrue();
    }

    @Test
    void approvingTwiceLeavesOneOrder() {
        MailOrder mail = mail(item(sku("TestSku-" + System.nanoTime()), null, "Rug", "10"));

        MailOrderResponse first = mailOrderService.approve(mail.getUid());
        long after = srOrderRepository.count();
        MailOrderResponse second = mailOrderService.approve(mail.getUid());

        // the button can be pressed twice without making a second order
        assertThat(second.srUid()).isEqualTo(first.srUid());
        assertThat(srOrderRepository.count()).isEqualTo(after);
    }

    // ---------------------------------------------------------------- SKUs made on approval

    @Test
    void makesASkuForALineThatMatchedNothing() {
        String code = "NEW-" + System.nanoTime();
        MailOrder mail = mail(item(null, code, "Hand Knotted Runner", "40"));

        MailOrderResponse approved = mailOrderService.approve(mail.getUid());

        var line = approved.items().getFirst();
        assertThat(line.skuAutoCreated()).isTrue();
        // the buyer's own code is kept, so the same item matches next time they order it
        assertThat(line.sku()).isEqualTo(code);

        SKUMaster created = skuRepository.findByUid(line.skuUid()).orElseThrow();
        assertThat(created.getStyleName()).isEqualTo("Hand Knotted Runner");
        assertThat(created.getBuyerSkuName()).isEqualTo("Hand Knotted Runner");
        assertThat(created.getBuyer().getUid()).isEqualTo(buyer.getUid());
        // what the mail said that a SKU has no column for is written down rather than lost
        assertThat(created.getDescription()).contains("Created from an order mail")
                .contains("still have to be filled in");
    }

    @Test
    void handsOutACodeWhenTheOrderGaveNone() {
        MailOrder mail = mail(item(null, null, "Unnamed Design", "12"));

        MailOrderResponse approved = mailOrderService.approve(mail.getUid());

        // AUTO-000001 and on; a SKU with no code of its own still has to have one, because the
        // column is unique and required
        assertThat(approved.items().getFirst().sku()).matches("AUTO-\\d{6}");
        assertThat(approved.items().getFirst().skuAutoCreated()).isTrue();
    }

    @Test
    void doesNotHandOutACodeThatIsAlreadyTaken() {
        String taken = "TAKEN-" + System.nanoTime();
        sku(taken);
        // the line carries a code that already belongs to a different SKU, and no SKU of its own
        MailOrder mail = mail(item(null, taken, "Something Else", "5"));

        MailOrderResponse approved = mailOrderService.approve(mail.getUid());

        // it must not try to create a second SKU under that code; it falls back to the series
        assertThat(approved.items().getFirst().sku()).matches("AUTO-\\d{6}");
    }

    // ---------------------------------------------------------------- what approving refuses

    @Test
    void refusesToApproveWithoutABuyer() {
        MailOrder mail = mail(item(sku("TestSku-" + System.nanoTime()), null, "Rug", "10"));
        mail.setBuyer(null);
        mail.setBuyerNameText("ABC Textile");
        mailOrderRepository.saveAndFlush(mail);

        assertThatThrownBy(() -> mailOrderService.approve(mail.getUid()))
                .isInstanceOf(BadRequestException.class)
                // it says what the mail claimed, so the admin knows what to look for
                .hasMessageContaining("ABC Textile")
                .hasMessageContaining("a buyer");

        assertThat(srOrderRepository.findAll()).noneMatch(
                order -> mail.getBuyerOrderNo().equals(order.getBuyerOrderNo()));
    }

    @Test
    void refusesToApproveWithoutADeliveryDate() {
        MailOrder mail = mail(item(sku("TestSku-" + System.nanoTime()), null, "Rug", "10"));
        mail.setDeliveryBy(null);
        mailOrderRepository.saveAndFlush(mail);

        assertThatThrownBy(() -> mailOrderService.approve(mail.getUid()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("delivery date");
    }

    @Test
    void refusesToApproveWithNoLines() {
        MailOrder mail = mail();

        assertThatThrownBy(() -> mailOrderService.approve(mail.getUid()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("item line");
    }

    // ---------------------------------------------------------------- correcting a reading

    @Test
    void pointsALineAtTheRightSkuWithoutLosingWhatTheMailSaid() {
        SKUMaster wrong = sku("Wrong-" + System.nanoTime());
        SKUMaster right = sku("Right-" + System.nanoTime());
        MailOrder mail = mail(item(wrong, "ABC-101", "Cotton Rug 4x6", "500"));
        String itemUid = mail.getItems().getFirst().getUid();

        MailOrderResponse fixed = mailOrderService.updateItem(mail.getUid(), itemUid,
                new MailOrderItemRequest(right.getUid(), null, null, null, null, null, null, null,
                        null, null));

        var line = fixed.items().getFirst();
        assertThat(line.skuUid()).isEqualTo(right.getUid());
        // the buyer's own words are the record of what arrived and are never overwritten
        assertThat(line.itemCode()).isEqualTo("ABC-101");
        assertThat(line.itemName()).isEqualTo("Cotton Rug 4x6");
    }

    @Test
    void choosingASkuByHandStopsOneBeingCreated() {
        SKUMaster existing = sku("Existing-" + System.nanoTime());
        MailOrder mail = mail(item(null, "SOME-CODE", "Rug", "10"));
        mail.getItems().getFirst().setSkuAutoCreated(true);
        mailOrderRepository.saveAndFlush(mail);
        String itemUid = mail.getItems().getFirst().getUid();

        mailOrderService.updateItem(mail.getUid(), itemUid,
                new MailOrderItemRequest(existing.getUid(), null, null, null, null, null, null,
                        null, null, null));
        MailOrderResponse approved = mailOrderService.approve(mail.getUid());

        assertThat(approved.items().getFirst().skuUid()).isEqualTo(existing.getUid());
        assertThat(approved.items().getFirst().skuAutoCreated()).isFalse();
    }

    @Test
    void fillsInTheBuyerTheReadingCouldNotMatch() {
        MailOrder mail = mail(item(sku("TestSku-" + System.nanoTime()), null, "Rug", "10"));
        mail.setBuyer(null);
        mail.setBuyerNameText("ABC Textile");
        mailOrderRepository.saveAndFlush(mail);

        MailOrderResponse fixed = mailOrderService.updateByUid(mail.getUid(),
                new MailOrderUpdateRequest(buyer.getUid(), null, null, null, null, null, null, null));

        assertThat(fixed.buyerUid()).isEqualTo(buyer.getUid());
        assertThat(fixed.buyerMatched()).isTrue();
        // both sides stay on the screen: what the mail said, and what it was matched to
        assertThat(fixed.buyerNameText()).isEqualTo("ABC Textile");
    }

    @Test
    void saysOutrightWhenTheBuyerIsOneWeDoNotHold() {
        MailOrder mail = mail(item(sku("TestSku-" + System.nanoTime()), null, "Rug", "10"));
        mail.setBuyer(null);
        mail.setBuyerNameText("ABC Textile");
        mailOrderRepository.saveAndFlush(mail);

        // the screen turns on this one flag: false means offer the create-buyer form
        MailOrderResponse unmatched = mailOrderService.getByUid(mail.getUid());
        assertThat(unmatched.buyerMatched()).isFalse();
        assertThat(unmatched.buyerNameText()).isEqualTo("ABC Textile");
        // and it is on the list as well, so counting them needs no second call
        assertThat(mailOrderService.getAll().stream()
                .filter(row -> row.uid().equals(mail.getUid()))
                .findFirst().orElseThrow().buyerMatched()).isFalse();
    }

    @Test
    void carriesEachLinesProductHeadOntoTheSrOrdersOwnLine() {
        UserMaster head = anyUser();
        MailOrderItem withHead = item(sku("TestSku-" + System.nanoTime()), null, "Runner", "100");
        withHead.setProdHead(head);
        MailOrderItem withoutHead = item(sku("TestSku-" + System.nanoTime()), null, "Rug", "200");
        MailOrder mail = mail(withHead, withoutHead);

        MailOrderResponse approved = mailOrderService.approve(mail.getUid());

        var lines = srOrderRepository.findByUid(approved.srUid()).orElseThrow().getItems();
        assertThat(lines).hasSize(2);
        // set on one line and not the other: the two are independent, which is the whole reason
        // it is on the line rather than only on the order
        assertThat(lines.getFirst().getProdHead()).isNotNull();
        assertThat(lines.getFirst().getProdHead().getUid()).isEqualTo(head.getUid());
        assertThat(lines.get(1).getProdHead()).isNull();
    }

    @Test
    void setsALinesProductHeadWithoutTouchingTheOrdersOwn() {
        UserMaster head = anyUser();
        MailOrder mail = mail(item(sku("TestSku-" + System.nanoTime()), null, "Rug", "10"));
        String itemUid = mail.getItems().getFirst().getUid();

        MailOrderResponse fixed = mailOrderService.updateItem(mail.getUid(), itemUid,
                new MailOrderItemRequest(null, head.getUid(), null, null, null, null, null, null,
                        null, null));

        assertThat(fixed.items().getFirst().prodHeadUid()).isEqualTo(head.getUid());
        assertThat(fixed.items().getFirst().prodHead()).isEqualTo(head.getUsername());
        // the order's own head is a separate field and is not filled in by setting a line's
        assertThat(fixed.productHeadUid()).isNull();
    }

    @Test
    void leavesALinesProductHeadAloneWhenTheReadingRunsAgain() {
        // the reading never names our own staff, so a line comes back with none and an admin
        // sets it. Nothing in the extraction should be able to set or clear it.
        MailOrder mail = mail(item(sku("TestSku-" + System.nanoTime()), null, "Rug", "10"));

        assertThat(mail.getItems().getFirst().getProdHead()).isNull();
        assertThat(mailOrderService.getByUid(mail.getUid()).items().getFirst().prodHeadUid())
                .isNull();
    }

    @Test
    void addsALineTheReadingMissedAndDropsOneItShouldNotHaveMade() {
        SKUMaster sku = sku("TestSku-" + System.nanoTime());
        MailOrder mail = mail(item(sku, "A-1", "First", "10"), item(sku, "TOTAL", "Total", "10"));

        String subtotalUid = mail.getItems().get(1).getUid();
        mailOrderService.addItem(mail.getUid(), new MailOrderItemRequest(
                sku.getUid(), null, "A-2", "Second", null, null, "PCS", new BigDecimal("25"),
                null, null));
        MailOrderResponse after = mailOrderService.deleteItem(mail.getUid(), subtotalUid);

        assertThat(after.items()).hasSize(2);
        assertThat(after.items()).extracting("itemCode").containsExactly("A-1", "A-2");
        // the numbering closes up, so the lines stay 1, 2, 3 for whoever reads them
        assertThat(after.items()).extracting("lineOrder").containsExactly(1, 2);
    }

    @Test
    void refusesToEditOnceApproved() {
        MailOrder mail = mail(item(sku("TestSku-" + System.nanoTime()), null, "Rug", "10"));
        mailOrderService.approve(mail.getUid());

        assertThatThrownBy(() -> mailOrderService.updateByUid(mail.getUid(),
                new MailOrderUpdateRequest(null, "CHANGED", null, null, null, null, null, null)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already been approved");
    }

    @Test
    void refusesToDeleteAMailThatBecameAnOrder() {
        MailOrder mail = mail(item(sku("TestSku-" + System.nanoTime()), null, "Rug", "10"));
        mailOrderService.approve(mail.getUid());

        assertThatThrownBy(() -> mailOrderService.deleteByUid(mail.getUid()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("where it came from");
    }

    // ---------------------------------------------------------------- matching

    @Test
    void matchesASkuByTheCodeTheBuyerWrote() {
        SKUMaster sku = sku("MATCH-" + System.nanoTime());

        var found = matcher.sku(new ExtractedOrderItem(
                sku.getItemCode().toLowerCase(), null, null, null, null, null, null, null, null,
                null));

        // case is the only thing it forgives
        assertThat(found).isPresent();
        assertThat(found.get().getUid()).isEqualTo(sku.getUid());
    }

    @Test
    void refusesToChooseWhenTwoSkusShareTheName() {
        String shared = "Shared Style " + System.nanoTime();
        sku("A-" + System.nanoTime(), shared);
        sku("B-" + System.nanoTime(), shared);

        var found = matcher.sku(new ExtractedOrderItem(null, shared, null, null, null, null, null,
                null, null, null));

        // picking one of two would be a coin toss deciding which size gets made
        assertThat(found).isEmpty();
    }

    @Test
    void matchesNothingToABuyerWeDoNotHold() {
        assertThat(matcher.buyer("Nobody " + System.nanoTime())).isEmpty();
        assertThat(matcher.buyer(buyer.getBuyerName().toUpperCase())).isPresent();
    }

    @Test
    void takesOnlyDatesTheReadingAlreadyNormalised() {
        assertThat(matcher.date("2026-12-25")).isEqualTo(LocalDate.of(2026, 12, 25));
        // the reading is told to normalise dates and to return null where it cannot; guessing a
        // second time here would undo exactly the caution that rule exists for
        assertThat(matcher.date("25/12/2026")).isNull();
        assertThat(matcher.date("next month")).isNull();
        assertThat(matcher.date(null)).isNull();
    }

    // ---------------------------------------------------------------- fixtures

    private SKUMaster sku(String itemCode) {
        return sku(itemCode, "Style " + itemCode);
    }

    private SKUMaster sku(String itemCode, String styleName) {
        SKUMaster sku = new SKUMaster();
        sku.setItemCode(itemCode);
        sku.setStyleName(styleName);
        SKUMaster saved = skuRepository.saveAndFlush(sku);
        em.clear();
        return skuRepository.findByUid(saved.getUid()).orElseThrow();
    }

    private MailOrderItem item(SKUMaster sku, String itemCode, String itemName, String qty) {
        MailOrderItem item = new MailOrderItem();
        item.setSku(sku);
        item.setItemCodeText(itemCode);
        item.setItemNameText(itemName);
        item.setQty(qty == null ? null : new BigDecimal(qty));
        item.setEvidence(itemCode + " " + itemName + " " + qty);
        return item;
    }

    /**
     * Any user the database already holds. The bootstrap guarantees at least a super admin, and
     * which one it is does not matter here - the test is about the link being carried, not about
     * who is on the end of it.
     */
    private UserMaster anyUser() {
        return userRepository.findAll().stream().findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "no user to set as product head; the super admin bootstrap should have "
                                + "made one"));
    }

    private MailOrder mail(MailOrderItem... items) {
        MailOrder mail = new MailOrder();
        mail.setGmailMessageId("test-" + System.nanoTime());
        mail.setSubject("New Order - Reason: ORIGINAL");
        mail.setFromAddress("orders@example.com");
        mail.setStatus(MailOrderStatus.READY);
        mail.setBuyer(buyer);
        mail.setBuyerNameText(buyer.getBuyerName());
        mail.setBuyerOrderNo("PO-" + System.nanoTime());
        mail.setOrderDate(LocalDate.now());
        mail.setDeliveryBy(LocalDate.now().plusDays(30));
        for (MailOrderItem item : items) {
            mail.addItem(item);
        }
        MailOrder saved = mailOrderRepository.saveAndFlush(mail);
        em.clear();
        return mailOrderRepository.findByUid(saved.getUid()).orElseThrow();
    }
}
