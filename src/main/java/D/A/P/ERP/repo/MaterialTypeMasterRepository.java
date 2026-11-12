package D.A.P.ERP.repo;

import D.A.P.ERP.entity.MaterialTypeMaster;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MaterialTypeMasterRepository extends JpaRepository<MaterialTypeMaster, Long> {

    Optional<MaterialTypeMaster> findByUid(String uid);

    boolean existsByMaterialTypeNameIgnoreCase(String materialTypeName);
}
