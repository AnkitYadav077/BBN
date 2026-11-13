package D.A.P.ERP.repo;

import D.A.P.ERP.entity.BuyerMaster;
import D.A.P.ERP.entity.CurrencyMaster;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BuyerMasterRepository extends JpaRepository<BuyerMaster, Long> {

    // the currency is shown in the response, so fetch it in the same query
    @EntityGraph(attributePaths = "currency")
    Optional<BuyerMaster> findByUid(String uid);

    @EntityGraph(attributePaths = "currency")
    @Override
    List<BuyerMaster> findAll();

    boolean existsByBuyerCode(String buyerCode);

    boolean existsByBuyerNameIgnoreCase(String buyerName);

    /**
     * The buyer whose name is exactly this, ignoring case.
     * <p>
     * Used when an order mail names its buyer in words and we have to find the master it means.
     * Exact on purpose: a near match is how "ABC Textile" quietly becomes an order for "ABC
     * Textiles Pvt Ltd", which is a different company with a different address and a different
     * set of prices. No match leaves the mail for an admin to point at the right buyer.
     */
    Optional<BuyerMaster> findByBuyerNameIgnoreCase(String buyerName);

    boolean existsByCurrency(CurrencyMaster currency);
}
