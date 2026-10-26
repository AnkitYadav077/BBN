package D.A.P.ERP.repo;

import D.A.P.ERP.entity.ShapeMaster;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ShapeMasterRepository extends JpaRepository<ShapeMaster, Long> {

    Optional<ShapeMaster> findByUid(String uid);

    boolean existsByShapeNameIgnoreCase(String shapeName);
}
