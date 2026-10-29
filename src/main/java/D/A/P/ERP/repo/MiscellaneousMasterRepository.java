package D.A.P.ERP.repo;

import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.MiscellaneousMaster;
import D.A.P.ERP.entity.SizeMaster;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface MiscellaneousMasterRepository extends JpaRepository<MiscellaneousMaster, Long> {

    // every link is shown in the response, so fetch them in the same query
    @EntityGraph(attributePaths = {"size", "size.unit", "colour"})
    Optional<MiscellaneousMaster> findByUid(String uid);

    @EntityGraph(attributePaths = {"size", "size.unit", "colour"})
    @Override
    List<MiscellaneousMaster> findAll();

    /**
     * Whether some other row already holds this exact combination. {@code excludeUid} is the row
     * being edited, so it cannot clash with itself; it is null when creating.
     * <p>
     * An optional link has to match null against null too: {@code e.unit = :unit} is never true
     * when both are missing, so two rows with no unit at all would not count as duplicates.
     */
    @Query("""
            select count(e) > 0 from MiscellaneousMaster e
            where lower(e.itemName) = lower(:itemName)
              and ((:size is null and e.size is null) or e.size = :size)
              and ((:colour is null and e.colour is null) or e.colour = :colour)
              and (:excludeUid is null or e.uid <> :excludeUid)
            """)
    boolean existsDuplicate(String itemName,
                            SizeMaster size,
                            ColourMaster colour,
                            String excludeUid);

    // the masters this points at check these before letting a row be deleted

    boolean existsBySize(SizeMaster size);

    boolean existsByColour(ColourMaster colour);
}
