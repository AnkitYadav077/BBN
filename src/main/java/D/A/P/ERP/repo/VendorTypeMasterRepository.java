package D.A.P.ERP.repo;

import D.A.P.ERP.entity.VendorTypeMaster;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface VendorTypeMasterRepository extends JpaRepository<VendorTypeMaster, Long> {

    Optional<VendorTypeMaster> findByUid(String uid);

    boolean existsByVendorTypeNameIgnoreCase(String vendorTypeName);
}
