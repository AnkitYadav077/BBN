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
    // line's SKU with its image, so fetch them in the same query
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

    @Query("select coalesce(max(o.ion), 0) from SROrder o")
    long highestIon();
}
