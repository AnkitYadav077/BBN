package D.A.P.ERP.utils;

import D.A.P.ERP.entity.PurchaseOrderItem;

/**
 * What makes one material requirement different from another: the material, the colour it is
 * wanted in, and the unit it is measured in.
 * <p>
 * This lives on its own because two unrelated places have to agree on it exactly - the screen
 * that adds requirements up, and the purchase orders cut against them. Were each to build the
 * key its own way, a difference between them would not fail: orders would simply stop matching
 * their requirement, drop out of the ordered total, and the same material could be bought twice.
 * <p>
 * Colour and unit are compared as text because that is how the approved copy of a BOM stores
 * them, and a purchase order line copies them from there unchanged.
 */
public final class RequirementKey {

    private RequirementKey() {
    }

    public static String of(String materialType, String materialUid, String colour, String unit) {
        return String.join("|", materialType, materialUid, String.valueOf(colour), String.valueOf(unit));
    }

    public static String of(PurchaseOrderItem line) {
        return of(line.getMaterialType().name(), line.materialUid(), line.getColour(),
                line.getUnitName());
    }
}
