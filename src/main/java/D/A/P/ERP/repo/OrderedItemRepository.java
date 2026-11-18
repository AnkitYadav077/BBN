package D.A.P.ERP.repo;

import D.A.P.ERP.entity.OrderedItem;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.enums.BomType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface OrderedItemRepository extends JpaRepository<OrderedItem, Long> {

    /**
     * Writes a BOM type onto the lines for one SKU that have none.
     * <p>
     * Called when a SKU gets its first and only BOM. Until then a line could not say which BOM
     * it was made to, because there was none; after it there is exactly one and no choice to
     * make. Filling it in is writing down the only possibility, not deciding anything - so it
     * does not send the order back for approval the way a real change of BOM does.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update OrderedItem i set i.bomType = :type where i.sku = :sku and i.bomType is null")
    int pinBomType(SKUMaster sku, BomType type);

    boolean existsBySku(SKUMaster sku);

    boolean existsByProdHead(UserMaster prodHead);
}
