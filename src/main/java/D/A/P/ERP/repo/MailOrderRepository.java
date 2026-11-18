package D.A.P.ERP.repo;

import D.A.P.ERP.entity.MailOrder;
import D.A.P.ERP.enums.MailOrderStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MailOrderRepository extends JpaRepository<MailOrder, Long> {

    // the buyer, the three users and every line's SKU are all shown in the
    // response. Attachments are left out and load on their own, batched by the @BatchSize on
    // the field: items is already joined here, and Hibernate cannot join-fetch two lists at once
    @EntityGraph(attributePaths = {"buyer", "merchandiser", "marketingHead",
            "productHead", "srOrder", "items", "items.sku", "items.sku.image",
            "items.prodHead", "items.colour", "items.size"})
    Optional<MailOrder> findByUid(String uid);

    @EntityGraph(attributePaths = {"buyer", "merchandiser", "marketingHead",
            "productHead", "srOrder", "items", "items.sku", "items.sku.image",
            "items.prodHead", "items.colour", "items.size"})
    @Override
    List<MailOrder> findAll();

    @EntityGraph(attributePaths = {"buyer", "merchandiser", "marketingHead",
            "productHead", "srOrder", "items", "items.sku", "items.sku.image",
            "items.prodHead", "items.colour", "items.size"})
    List<MailOrder> findByStatus(MailOrderStatus status);

    /**
     * The mail with this Gmail id, if we have already seen it.
     * <p>
     * Asked before every fetch. Gmail's notifications arrive at least once and sometimes more,
     * so a mail is offered to us repeatedly; this is the first of the two things that stop it
     * being read twice, and the unique column on the table is the second.
     */
    Optional<MailOrder> findByGmailMessageId(String gmailMessageId);

    boolean existsByGmailMessageId(String gmailMessageId);

    /**
     * Mails already turned into an SR order for this buyer's order number. Used to warn, not to
     * refuse: a buyer really does send a revision under the same number, and only a person can
     * tell that from an accident.
     */
    List<MailOrder> findByBuyerOrderNoIgnoreCaseAndStatus(String buyerOrderNo, MailOrderStatus status);
}
