package D.A.P.ERP.repo;

import D.A.P.ERP.entity.PlantUnitMaster;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PlantUnitMasterRepository extends JpaRepository<PlantUnitMaster, Long> {

    Optional<PlantUnitMaster> findByUid(String uid);

    boolean existsByPlantUnitNameIgnoreCase(String plantUnitName);
}
