package D.A.P.ERP.repo;

import D.A.P.ERP.entity.ColourMaster;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ColourMasterRepository extends JpaRepository<ColourMaster, Long> {

    Optional<ColourMaster> findByUid(String uid);

    boolean existsByColourNameIgnoreCase(String colourName);

    // an order writes the colour as a word; this is how that word becomes a row
    Optional<ColourMaster> findByColourNameIgnoreCase(String colourName);
}
