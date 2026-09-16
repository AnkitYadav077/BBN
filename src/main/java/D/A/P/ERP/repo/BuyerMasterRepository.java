package D.A.P.ERP.repo;

import D.A.P.ERP.entity.BuyerMaster;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BuyerMasterRepository extends JpaRepository<BuyerMaster, Long> {

    Optional<BuyerMaster> findByUid(String uid);

    boolean existsByBuyerCode(String buyerCode);
}
