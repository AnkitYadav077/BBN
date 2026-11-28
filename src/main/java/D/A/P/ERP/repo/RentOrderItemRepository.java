package D.A.P.ERP.repo;

import D.A.P.ERP.entity.ItemMaster;
import D.A.P.ERP.entity.RentOrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RentOrderItemRepository extends JpaRepository<RentOrderItem, Long> {

    // asked before an item is deleted
    boolean existsByItem(ItemMaster item);
}
