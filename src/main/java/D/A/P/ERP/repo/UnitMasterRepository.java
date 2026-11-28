package D.A.P.ERP.repo;

import D.A.P.ERP.entity.UnitMaster;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UnitMasterRepository extends JpaRepository<UnitMaster, Long> {

    Optional<UnitMaster> findByUid(String uid);

    boolean existsByUnitNameIgnoreCase(String unitName);

    boolean existsByCodeIgnoreCase(String code);
}
