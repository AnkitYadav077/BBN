package D.A.P.ERP.repo;

import D.A.P.ERP.entity.ColorMaster;
import D.A.P.ERP.entity.ItemMaster;
import D.A.P.ERP.entity.ItemTypeMaster;
import D.A.P.ERP.entity.QualityMaster;
import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.entity.UnitMaster;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ItemMasterRepository extends JpaRepository<ItemMaster, Long> {

    // every link is shown in the response, so fetch them in the same query
    @EntityGraph(attributePaths = {"itemType", "unit", "quality", "size", "color"})
    Optional<ItemMaster> findByUid(String uid);

    @EntityGraph(attributePaths = {"itemType", "unit", "quality", "size", "color"})
    @Override
    List<ItemMaster> findAll();

    boolean existsByItemNameIgnoreCase(String itemName);

    // asked before a linked master is deleted
    boolean existsByItemType(ItemTypeMaster itemType);

    boolean existsByUnit(UnitMaster unit);

    boolean existsByQuality(QualityMaster quality);

    boolean existsBySize(SizeMaster size);

    boolean existsByColor(ColorMaster color);
}
