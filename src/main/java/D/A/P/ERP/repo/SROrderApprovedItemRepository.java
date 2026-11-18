package D.A.P.ERP.repo;

import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.SROrderApprovedItem;
import D.A.P.ERP.enums.BomType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/**
 * The approved copies of order lines. There is no API behind this - the rows appear and
 * disappear as orders are approved - and the one query here exists for a single purpose, which
 * is explained on it.
 */
public interface SROrderApprovedItemRepository extends JpaRepository<SROrderApprovedItem, Long> {

    /**
     * Writes a BOM type onto the approved copies of lines for one SKU that have none.
     * <p>
     * An approved copy is normally frozen, on purpose: it is what stops an edit moving an order
     * somebody has already committed to. This one write is allowed through it, and the reason is
     * that it moves nothing. A line with no BOM type is already being made to the SKU's BOM -
     * material requirements and production both fall back to it - so filling the null changes no
     * quantity, no order and no number. It only makes the record say what the system was already
     * doing.
     * <p>
     * It is only ever called when the SKU has exactly one BOM, so there is no choice being made
     * here either.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update SROrderApprovedItem i set i.bomType = :type
            where i.sku = :sku and i.bomType is null
            """)
    int pinBomType(SKUMaster sku, BomType type);
}
