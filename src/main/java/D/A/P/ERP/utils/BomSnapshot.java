package D.A.P.ERP.utils;

import D.A.P.ERP.entity.Bom;
import D.A.P.ERP.entity.BomAccessory;
import D.A.P.ERP.entity.BomApprovedLine;
import D.A.P.ERP.entity.BomSubItem;
import D.A.P.ERP.entity.BomYarn;
import D.A.P.ERP.entity.PStageMaster;
import D.A.P.ERP.entity.UnitMaster;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Flattens a BOM's three lists into the one shape material requirements read: the names
 * resolved, the kinds in one list, in the order the BOM shows them.
 * <p>
 * Used twice. {@code BomService} saves the result when a BOM is approved, so requirements read
 * what was signed off rather than what someone is halfway through editing.
 * {@code MaterialRequirementService} builds it on the fly for a BOM approved before the saved
 * copy existed, which has none to read.
 */
public final class BomSnapshot {

    private BomSnapshot() {
    }

    public static List<BomApprovedLine> of(Bom bom) {
        List<BomApprovedLine> lines = new ArrayList<>();
        for (BomYarn line : bom.getYarns()) {
            lines.add(line("YARN", line.getYarn().getUid(), line.getYarn().getYarnName(),
                    // the colour the BOM asks for, falling back to the one the yarn is filed under
                    line.getColour() != null ? line.getColour().getColourName()
                            : line.getYarn().getColour() == null ? null
                            : line.getYarn().getColour().getColourName(),
                    null, line.getPstage(), line.isDyeing(), line.getQty(), line.getWaste(),
                    line.getUnit(), line.getYarn().getUnit(), lines.size()));
        }
        for (BomSubItem line : bom.getSubItems()) {
            lines.add(line("SUB_ITEM", line.getSubItem().getUid(), line.getSubItem().getItemName(),
                    line.getSubItem().getColour() == null ? null
                            : line.getSubItem().getColour().getColourName(),
                    line.getSubItem().getSize() == null ? null
                            : line.getSubItem().getSize().getSizeName(),
                    line.getPstage(), false, line.getQty(), line.getWaste(),
                    line.getUnit(), line.getSubItem().getUnit(), lines.size()));
        }
        for (BomAccessory line : bom.getAccessories()) {
            lines.add(line("ACCESSORIES", line.getAccessories().getUid(),
                    line.getAccessories().getAccessoriesName(), null,
                    line.getAccessories().getSize() == null ? null
                            : line.getAccessories().getSize().getSizeName(),
                    line.getPstage(), false, line.getQty(), line.getWaste(),
                    line.getUnit(), line.getAccessories().getUnit(), lines.size()));
        }
        return lines;
    }

    private static BomApprovedLine line(String type, String materialUid, String name, String colour,
                                        String size, PStageMaster pstage, boolean dyed,
                                        BigDecimal qty, BigDecimal waste, UnitMaster lineUnit,
                                        UnitMaster materialUnit, int order) {
        BomApprovedLine line = new BomApprovedLine();
        line.setMaterialType(type);
        line.setMaterialUid(materialUid);
        line.setMaterialName(name);
        line.setColour(colour);
        line.setSize(size);
        line.setStage(pstage == null ? null : pstage.getPstageName());
        line.setDyed(dyed);
        line.setUnitQty(qty);
        line.setWaste(waste);
        // the unit the line names, or the one the material is normally measured in
        UnitMaster unit = lineUnit != null ? lineUnit : materialUnit;
        line.setUnitName(unit == null ? null : unit.getUnitName());
        line.setLineOrder(order);
        return line;
    }
}
