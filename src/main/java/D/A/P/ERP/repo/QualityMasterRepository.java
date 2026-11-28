package D.A.P.ERP.repo;

import D.A.P.ERP.entity.QualityMaster;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface QualityMasterRepository extends JpaRepository<QualityMaster, Long> {

    Optional<QualityMaster> findByUid(String uid);

    boolean existsByQualityNameIgnoreCase(String qualityName);
}
