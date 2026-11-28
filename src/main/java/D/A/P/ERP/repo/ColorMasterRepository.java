package D.A.P.ERP.repo;

import D.A.P.ERP.entity.ColorMaster;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ColorMasterRepository extends JpaRepository<ColorMaster, Long> {

    Optional<ColorMaster> findByUid(String uid);

    boolean existsByColorNameIgnoreCase(String colorName);
}
