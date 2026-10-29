package D.A.P.ERP.repo;

import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.ItemTypeMaster;
import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.entity.SubItemMaster;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface SubItemMasterRepository extends JpaRepository<SubItemMaster, Long> {

    // every link is shown in the response, so fetch them in the same query
    @EntityGraph(attributePaths = {"colour", "size", "size.unit", "itemType"})
    Optional<SubItemMaster> findByUid(String uid);

    @EntityGraph(attributePaths = {"colour", "size", "size.unit", "itemType"})
    @Override
    List<SubItemMaster> findAll();

    /**
     * Whether some other row already holds this exact combination. {@code excludeUid} is the row
     * being edited, so it cannot clash with itself; it is null when creating.
     */
    @Query("""
            select count(e) > 0 from SubItemMaster e
            where lower(e.itemName) = lower(:itemName)
              and e.colour = :colour
              and e.size = :size
              and e.itemType = :itemType
              and (:excludeUid is null or e.uid <> :excludeUid)
            """)
    boolean existsDuplicate(String itemName,
                            ColourMaster colour, SizeMaster size, ItemTypeMaster itemType,
                            String excludeUid);

    // the masters this points at check these before letting a row be deleted

    boolean existsByColour(ColourMaster colour);

    boolean existsBySize(SizeMaster size);

    boolean existsByItemType(ItemTypeMaster itemType);
}
