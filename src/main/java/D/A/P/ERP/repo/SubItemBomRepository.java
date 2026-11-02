package D.A.P.ERP.repo;

import D.A.P.ERP.entity.SubItemBom;
import D.A.P.ERP.entity.SubItemMaster;
import D.A.P.ERP.entity.YarnMaster;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SubItemBomRepository extends JpaRepository<SubItemBom, Long> {

    // Only the sub item and its own links are fetched here. Hibernate cannot join-fetch more
    // than one list at a time, and the two joined together would multiply out anyway. The lists
    // load on their own, batched 50 at a time by the @BatchSize on each.
    @EntityGraph(attributePaths = {"subItem", "subItem.colour", "subItem.size", "subItem.unit"})
    Optional<SubItemBom> findByUid(String uid);

    @EntityGraph(attributePaths = {"subItem", "subItem.colour", "subItem.size", "subItem.unit"})
    @Override
    List<SubItemBom> findAll();

    @EntityGraph(attributePaths = {"subItem", "subItem.colour", "subItem.size", "subItem.unit"})
    Optional<SubItemBom> findBySubItemUid(String subItemUid);

    /**
     * The BOMs of many sub items in one query. Material requirements walk down from a SKU's BOM
     * into the sub items on it, and this is what stops that walk costing a query per line.
     */
    @EntityGraph(attributePaths = {"subItem", "subItem.colour", "subItem.size", "subItem.unit"})
    List<SubItemBom> findBySubItemUidIn(Collection<String> subItemUids);

    @EntityGraph(attributePaths = {"subItem", "subItem.colour", "subItem.size", "subItem.unit"})
    List<SubItemBom> findByStatus(boolean status);

    boolean existsBySubItem(SubItemMaster subItem);

    /**
     * Whether any sub item BOM anywhere still lists this material. The masters ask before letting
     * one of their rows be deleted, the same way they ask {@code BomRepository}.
     */
    @Query("select count(l) > 0 from SubItemBomYarn l where l.yarn = :yarn")
    boolean isYarnUsed(YarnMaster yarn);

    @Query("select count(l) > 0 from SubItemBomSubItem l where l.subItem = :subItem")
    boolean isSubItemUsed(SubItemMaster subItem);

    /**
     * The sub items one sub item's BOM asks for, by uid. Used to walk the tree when checking that
     * a new line would not put a sub item inside its own BOM.
     */
    @Query("""
            select l.subItem.uid from SubItemBomSubItem l
            where l.bom.subItem.uid = :subItemUid
            """)
    List<String> childSubItemUids(String subItemUid);
}
