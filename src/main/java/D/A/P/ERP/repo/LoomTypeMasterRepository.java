package D.A.P.ERP.repo;

import D.A.P.ERP.entity.LoomTypeMaster;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LoomTypeMasterRepository extends JpaRepository<LoomTypeMaster, Long> {

    Optional<LoomTypeMaster> findByUid(String uid);

    boolean existsByLoomTypeNameIgnoreCase(String loomTypeName);
}
