package D.A.P.ERP.repo;

import D.A.P.ERP.entity.CurrencyMaster;
import D.A.P.ERP.entity.SROrder;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface SROrderRepository extends JpaRepository<SROrder, Long> {

    // the buyer, the currency and the three users are all shown in the response, and so is each
    // line's SKU with its image, so fetch them in the same query.
    //
    // approvedItems is deliberately left out: items is already joined here and Hibernate cannot
    // join-fetch two lists at once. Material requirements read the copy, and it loads on its own,
    // batched by the @BatchSize on the field.
    @EntityGraph(attributePaths = {"buyer", "currency", "merchandiser", "marketingHead", "productHead",
            "items", "items.sku", "items.sku.image",
            "items.sku.colour", "items.sku.size"})
    Optional<SROrder> findByUid(String uid);

    @EntityGraph(attributePaths = {"buyer", "currency", "merchandiser", "marketingHead", "productHead",
            "items", "items.sku", "items.sku.image",
            "items.sku.colour", "items.sku.size"})
    Optional<SROrder> findByIon(Long ion);

    @EntityGraph(attributePaths = {"buyer", "currency", "merchandiser", "marketingHead", "productHead",
            "items", "items.sku", "items.sku.image",
            "items.sku.colour", "items.sku.size"})
    @Override
    List<SROrder> findAll();

    boolean existsByCurrency(CurrencyMaster currency);

    @EntityGraph(attributePaths = {"buyer", "currency", "merchandiser", "marketingHead", "productHead",
            "items", "items.sku", "items.sku.image",
            "items.sku.colour", "items.sku.size"})
    List<SROrder> findByApproved(boolean approved);

    /**
     * Orders that have ever been approved, which is what material requirements list. One edited
     * since is no longer approved but still has a last approved state to show, so it belongs
     * here; one never approved has nothing to show and does not.
     */
    // approvedItems is the only list fetched here, so it can be joined: this query does not
    // touch items, and Hibernate cannot join-fetch two lists at once
    @EntityGraph(attributePaths = {"buyer", "currency", "merchandiser", "marketingHead",
            "productHead", "approvedItems", "approvedItems.sku", "approvedItems.sku.image",
            "approvedItems.sku.colour", "approvedItems.sku.size", "approvedItems.prodHead"})
    List<SROrder> findByEverApproved(boolean everApproved);

    /**
     * The same list narrowed to one buyer, which is what the production screen asks for: pick a
     * buyer and only that buyer's orders are offered.
     */
    @EntityGraph(attributePaths = {"buyer", "currency", "merchandiser", "marketingHead",
            "productHead", "approvedItems", "approvedItems.sku", "approvedItems.sku.image",
            "approvedItems.sku.colour", "approvedItems.sku.size", "approvedItems.prodHead"})
    List<SROrder> findByEverApprovedAndBuyerUid(boolean everApproved, String buyerUid);

    @Query("select coalesce(max(o.ion), 0) from SROrder o")
    long highestIon();
}
