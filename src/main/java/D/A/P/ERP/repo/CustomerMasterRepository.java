package D.A.P.ERP.repo;

import D.A.P.ERP.entity.CustomerMaster;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CustomerMasterRepository extends JpaRepository<CustomerMaster, Long> {

    Optional<CustomerMaster> findByUid(String uid);

    boolean existsByCustomerNameIgnoreCase(String customerName);
}
