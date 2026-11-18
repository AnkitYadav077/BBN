package D.A.P.ERP.repo;

import D.A.P.ERP.entity.AccessoriesMaster;
import D.A.P.ERP.entity.Bom;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.SubItemMaster;
import D.A.P.ERP.entity.YarnMaster;
import D.A.P.ERP.enums.BomType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BomRepository extends JpaRepository<Bom, Long> {

    // Only the SKU is fetched here. Hibernate cannot join-fetch more than one list at a time,
    // and three joined together would multiply out anyway - 10 yarns, 5 sub items and 4
    // accessories would come back as 200 rows. The three lists load on their own, batched 50 at
    // a time by the @BatchSize on each, so a page of BOMs costs three extra queries, not three
    // per BOM.
    @EntityGraph(attributePaths = {"sku", "sku.image"})
    Optional<Bom> findByUid(String uid);

    @EntityGraph(attributePaths = {"sku", "sku.image"})
    @Override
    List<Bom> findAll();

    @EntityGraph(attributePaths = {"sku", "sku.image"})
    List<Bom> findBySkuUid(String skuUid);

    // every BOM of every SKU on one order, in a single query rather than one per line
    @EntityGraph(attributePaths = {"sku", "sku.image"})
    List<Bom> findBySkuUidIn(Collection<String> skuUids);

    @EntityGraph(attributePaths = {"sku", "sku.image"})
    List<Bom> findByStatus(boolean status);

    /**
     * The SKU's most recently made BOM, which is the one an order line falls back on when
     * nobody picks a type. Ordered by id rather than by date: two BOMs made in the same
     * millisecond would tie on the date, and the ids never do.
     */
    Optional<Bom> findFirstBySkuOrderByIdDesc(SKUMaster sku);

    boolean existsBySkuAndType(SKUMaster sku, BomType type);

    // one BOM means there is nothing to choose between; see BomService#pinWhereThereIsNoChoice
    long countBySku(SKUMaster sku);

    boolean existsBySku(SKUMaster sku);

    /**
     * Whether any BOM anywhere still lists this material. The masters ask before letting one of
     * their rows be deleted.
     */
    @Query("select count(l) > 0 from BomYarn l where l.yarn = :yarn")
    boolean isYarnUsed(YarnMaster yarn);

    @Query("select count(l) > 0 from BomSubItem l where l.subItem = :subItem")
    boolean isSubItemUsed(SubItemMaster subItem);

    @Query("select count(l) > 0 from BomAccessory l where l.accessories = :accessories")
    boolean isAccessoryUsed(AccessoriesMaster accessories);
}
