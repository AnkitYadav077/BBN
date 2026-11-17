package D.A.P.ERP.payload.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * One production stage of one SKU on one SR order: where it falls in the run, how much of it has
 * been given out already, and what the SKU is made of at that stage.
 * <p>
 * The three quantities are the screen's ORDER QTY, GIVEN and BALANCE columns. Given counts every
 * production order cut for this SKU at this stage on this SR order, approved or not - pieces
 * already committed to a vendor are not available to commit again.
 */
public record ProductionPlanStageResponse(
        String pstageUid,
        String pstage,
        /** 1, 2, 3 ... the order the stages run in for this SKU. */
        Integer sequence,
        BigDecimal orderQty,
        BigDecimal given,
        BigDecimal balance,
        /**
         * What one piece takes at this stage, from the SKU's BOM as it was last approved. Empty
         * when the BOM lists nothing at this stage - which is normal, not an error: a stage can
         * be pure labour.
         */
        List<ProductionBomLineResponse> materials
) {
}
