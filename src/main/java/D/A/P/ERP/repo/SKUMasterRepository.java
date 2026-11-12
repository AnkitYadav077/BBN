package D.A.P.ERP.repo;

import D.A.P.ERP.entity.BuyerMaster;
import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.MaterialTypeMaster;
import D.A.P.ERP.entity.LoomTypeMaster;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.ShapeMaster;
import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.entity.UnitMaster;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SKUMasterRepository extends JpaRepository<SKUMaster, Long> {

    // every link is shown in the response, and so is the image, so fetch them in the same query
    @EntityGraph(attributePaths = {"materialType", "buyer", "size", "size.unit", "colour", "loomType", "shape", "unit",
            "image"})
    Optional<SKUMaster> findByUid(String uid);

    @EntityGraph(attributePaths = {"materialType", "buyer", "size", "size.unit", "colour", "loomType", "shape", "unit",
            "image"})
    @Override
    List<SKUMaster> findAll();

    boolean existsByItemCodeIgnoreCase(String itemCode);

    boolean existsByBarcodeNoIgnoreCase(String barcodeNo);

    boolean existsByMaterialType(MaterialTypeMaster materialType);

    boolean existsByBuyer(BuyerMaster buyer);

    boolean existsBySize(SizeMaster size);

    boolean existsByColour(ColourMaster colour);

    boolean existsByLoomType(LoomTypeMaster loomType);

    boolean existsByShape(ShapeMaster shape);

    boolean existsByUnit(UnitMaster unit);
}
