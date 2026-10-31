package D.A.P.ERP.payload.response;

import java.util.List;

/**
 * A BOM as it stood when it was last approved, for the screens that have to agree with what the
 * material requirements say.
 * <p>
 * {@code status} is the live BOM's: false means someone is part way through changing it, and the
 * materials below are still the ones that were signed off. To see or edit what they are changing
 * it to, read the BOM itself at {@code /api/v1/boms/{uid}}.
 * <p>
 * {@code materials} is empty when the BOM has never been approved.
 */
public record ApprovedBomResponse(
        String uid,
        String type,
        boolean status,
        String remarks,
        List<MaterialLineResponse> materials
) {
}
