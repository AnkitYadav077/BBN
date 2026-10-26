package D.A.P.ERP.repo;

import D.A.P.ERP.entity.ItemTypeMaster;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ItemTypeMasterRepository extends JpaRepository<ItemTypeMaster, Long> {

    Optional<ItemTypeMaster> findByUid(String uid);

    boolean existsByItemTypeNameIgnoreCase(String itemTypeName);
}
