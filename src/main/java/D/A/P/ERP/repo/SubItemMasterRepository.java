package D.A.P.ERP.repo;

import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.MaterialTypeMaster;
import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.entity.SubItemMaster;
import D.A.P.ERP.entity.UnitMaster;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface SubItemMasterRepository extends JpaRepository<SubItemMaster, Long> {

    // every link is shown in the response, so fetch them in the same query
    @EntityGraph(attributePaths = {"colour", "size", "size.unit", "materialType", "unit"})
    Optional<SubItemMaster> findByUid(String uid);

    @EntityGraph(attributePaths = {"colour", "size", "size.unit", "materialType", "unit"})
    @Override
    List<SubItemMaster> findAll();

    /**
     * Whether some other row already holds this exact combination. {@code excludeUid} is the row
     * being edited, so it cannot clash with itself; it is null when creating.
     * <p>
     * An optional link has to match null against null too: {@code e.unit = :unit} is never true
     * when both are missing, so two rows with no unit at all would not count as duplicates.
     */
    @Query("""
            select count(e) > 0 from SubItemMaster e
            where lower(e.itemName) = lower(:itemName)
              and e.colour = :colour
              and e.size = :size
              and e.materialType = :materialType
              and ((:unit is null and e.unit is null) or e.unit = :unit)
              and (:excludeUid is null or e.uid <> :excludeUid)
            """)
    boolean existsDuplicate(String itemName,
                            ColourMaster colour,
                            SizeMaster size,
                            MaterialTypeMaster materialType,
                            UnitMaster unit,
                            String excludeUid);

    // the masters this points at check these before letting a row be deleted

    boolean existsByColour(ColourMaster colour);

    boolean existsBySize(SizeMaster size);

    boolean existsByMaterialType(MaterialTypeMaster materialType);

    boolean existsByUnit(UnitMaster unit);
}
