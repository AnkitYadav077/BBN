package D.A.P.ERP.repo;

import D.A.P.ERP.entity.VendorMaster;
import D.A.P.ERP.entity.VendorTypeMaster;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VendorMasterRepository extends JpaRepository<VendorMaster, Long> {

    // the type is shown on every response, so fetch it in the same query
    @EntityGraph(attributePaths = {"vendorType"})
    Optional<VendorMaster> findByUid(String uid);

    @EntityGraph(attributePaths = {"vendorType"})
    @Override
    List<VendorMaster> findAll();

    @EntityGraph(attributePaths = {"vendorType"})
    List<VendorMaster> findByStatus(boolean status);

    /**
     * Whether any vendor is filed under this type. The type master asks before letting one of
     * its rows be deleted.
     */
    boolean existsByVendorType(VendorTypeMaster vendorType);

    // Each of the four is checked on its own, so the refusal can name the one that clashed.
    // They are asked only when a value was given: an empty one never clashes, because two
    // vendors with no GST number yet are two different vendors rather than the same one twice.

    boolean existsBySupplierNameIgnoreCase(String supplierName);

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByGstNumberIgnoreCase(String gstNumber);

    boolean existsByPanNumberIgnoreCase(String panNumber);

    // the same four while editing, so a vendor does not clash with itself

    boolean existsBySupplierNameIgnoreCaseAndUidNot(String supplierName, String uid);

    boolean existsByCodeIgnoreCaseAndUidNot(String code, String uid);

    boolean existsByGstNumberIgnoreCaseAndUidNot(String gstNumber, String uid);

    boolean existsByPanNumberIgnoreCaseAndUidNot(String panNumber, String uid);
}
