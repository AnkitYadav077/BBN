package D.A.P.ERP.repo;

import D.A.P.ERP.entity.OrderedItem;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.UserMaster;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderedItemRepository extends JpaRepository<OrderedItem, Long> {

    boolean existsBySku(SKUMaster sku);

    boolean existsByProdHead(UserMaster prodHead);
}
