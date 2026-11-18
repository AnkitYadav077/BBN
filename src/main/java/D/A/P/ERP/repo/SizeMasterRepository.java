package D.A.P.ERP.repo;

import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.entity.UnitMaster;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SizeMasterRepository extends JpaRepository<SizeMaster, Long> {

    // the unit is shown in the response, so fetch it in the same query
    @EntityGraph(attributePaths = "unit")
    Optional<SizeMaster> findByUid(String uid);

    @EntityGraph(attributePaths = "unit")
    @Override
    List<SizeMaster> findAll();

    boolean existsBySizeNameIgnoreCase(String sizeName);

    // an order writes the size as a word; this is how that word becomes a row
    Optional<SizeMaster> findBySizeNameIgnoreCase(String sizeName);

    boolean existsByUnit(UnitMaster unit);
}
