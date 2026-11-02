package D.A.P.ERP.utils;

import D.A.P.ERP.entity.PStageMaster;
import D.A.P.ERP.entity.SubItemBom;
import D.A.P.ERP.entity.SubItemBomApprovedLine;
import D.A.P.ERP.entity.SubItemBomSubItem;
import D.A.P.ERP.entity.SubItemBomYarn;
import D.A.P.ERP.entity.UnitMaster;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Flattens a sub item's BOM into the one shape material requirements read: the names resolved,
 * both kinds in one list, in the order the BOM shows them.
 * <p>
 * The counterpart of {@link BomSnapshot}, for one level further down. {@code SubItemBomService}
 * saves the result when a sub item BOM is approved, so requirements read what was signed off
 * rather than what someone is halfway through editing.
 */
public final class SubItemBomSnapshot {

    private SubItemBomSnapshot() {
    }

    public static List<SubItemBomApprovedLine> of(SubItemBom bom) {
        List<SubItemBomApprovedLine> lines = new ArrayList<>();
        for (SubItemBomYarn line : bom.getYarns()) {
            lines.add(line("YARN", line.getYarn().getUid(), line.getYarn().getYarnName(),
                    // the colour the BOM asks for, falling back to the one the yarn is filed under
                    line.getColour() != null ? line.getColour().getColourName()
                            : line.getYarn().getColour() == null ? null
                            : line.getYarn().getColour().getColourName(),
                    null, line.getPstage(), line.isDyeing(), line.getQty(), line.getWaste(),
                    line.getUnit(), line.getYarn().getUnit(), lines.size()));
        }
        for (SubItemBomSubItem line : bom.getSubItems()) {
            lines.add(line("SUB_ITEM", line.getSubItem().getUid(), line.getSubItem().getItemName(),
                    line.getSubItem().getColour() == null ? null
                            : line.getSubItem().getColour().getColourName(),
                    line.getSubItem().getSize() == null ? null
                            : line.getSubItem().getSize().getSizeName(),
                    line.getPstage(), false, line.getQty(), line.getWaste(),
                    line.getUnit(), line.getSubItem().getUnit(), lines.size()));
        }
        return lines;
    }

    private static SubItemBomApprovedLine line(String type, String materialUid, String name,
                                               String colour, String size, PStageMaster pstage,
                                               boolean dyed, BigDecimal qty, BigDecimal waste,
                                               UnitMaster lineUnit, UnitMaster materialUnit,
                                               int order) {
        SubItemBomApprovedLine line = new SubItemBomApprovedLine();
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
