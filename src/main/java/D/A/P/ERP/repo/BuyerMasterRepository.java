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

    boolean existsByCurrency(CurrencyMaster currency);
}
