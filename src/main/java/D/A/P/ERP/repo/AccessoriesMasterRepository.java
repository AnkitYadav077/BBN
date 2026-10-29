package D.A.P.ERP.repo;

import D.A.P.ERP.entity.AccessoriesMaster;
import D.A.P.ERP.entity.SizeMaster;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface AccessoriesMasterRepository extends JpaRepository<AccessoriesMaster, Long> {

    // every link is shown in the response, so fetch them in the same query
    @EntityGraph(attributePaths = {"size", "size.unit"})
    Optional<AccessoriesMaster> findByUid(String uid);

    @EntityGraph(attributePaths = {"size", "size.unit"})
    @Override
    List<AccessoriesMaster> findAll();

    /**
     * Whether some other row already holds this exact combination. {@code excludeUid} is the row
     * being edited, so it cannot clash with itself; it is null when creating.
     */
    @Query("""
            select count(e) > 0 from AccessoriesMaster e
            where lower(e.accessoriesName) = lower(:accessoriesName)
              and e.size = :size
              and lower(e.quality) = lower(:quality)
              and (:excludeUid is null or e.uid <> :excludeUid)
            """)
    boolean existsDuplicate(String accessoriesName,
                            SizeMaster size, String quality,
                            String excludeUid);

    // the masters this points at check these before letting a row be deleted

    boolean existsBySize(SizeMaster size);
}
