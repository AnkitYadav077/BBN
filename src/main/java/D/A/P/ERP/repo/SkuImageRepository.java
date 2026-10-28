package D.A.P.ERP.repo;

import D.A.P.ERP.entity.SkuImage;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SkuImageRepository extends JpaRepository<SkuImage, Long> {

    // the SKU is needed to build the download URL, so fetch it in the same query
    @EntityGraph(attributePaths = "sku")
    Optional<SkuImage> findBySkuUid(String skuUid);
}
