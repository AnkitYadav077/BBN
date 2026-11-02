package D.A.P.ERP.utils;

import D.A.P.ERP.entity.Bom;
import D.A.P.ERP.entity.BomApprovedLine;
import D.A.P.ERP.entity.SubItemBom;
import D.A.P.ERP.entity.SubItemBomApprovedLine;
import D.A.P.ERP.payload.response.MaterialLineResponse;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves a BOM is opened all the way down and that the arithmetic compounds as it goes.
 * <p>
 * Worth testing on its own because nothing else catches it: the numbers look plausible whether
 * the nesting works or not, and a loop between two sub item BOMs would hang the requirements
 * screen rather than fail loudly.
 */
class MaterialLinesTest {

    private static final BigDecimal ORDER_QTY = new BigDecimal("1200");

    // ---------------------------------------------------------------- the flat case

    @Test
    void readsTheLinesApprovedOnTheBom() {
        Bom bom = bom(yarnLine("Polysheet", "Y1", "0.005", null),
                accessoryLine("Carton", "A1", "0.05", "5"));

        List<MaterialLineResponse> lines = MaterialLines.of(bom, ORDER_QTY, noSubItemBoms());

        assertThat(lines).extracting(MaterialLineResponse::material,
                        MaterialLineResponse::reqdQty, MaterialLineResponse::level)
                .containsExactly(
                        tuple3("Polysheet", "6.0000", 0),
                        tuple3("Carton", "63.0000", 0));
        assertThat(lines).allMatch(line -> line.parent() == null && line.parentUid() == null);
    }

    @Test
    void givesNothingForABomThatWasNeverApproved() {
        Bom bom = new Bom();
        bom.setStatus(false);

        assertThat(MaterialLines.of(bom, ORDER_QTY, noSubItemBoms())).isEmpty();
    }

    @Test
    void givesNothingWhenThereIsNoBomAtAll() {
        assertThat(MaterialLines.of(null, ORDER_QTY, noSubItemBoms())).isEmpty();
    }

    // ---------------------------------------------------------------- opening a sub item

    @Test
    void opensTheBomOfASubItemOnTheBom() {
        Bom bom = bom(subItemLine("Duck Fabric", "S1", "0.22", null));
        // 0.22 x 1200 = 264 of the fabric, and each one takes 1.1 of the yarn
        SubItemBom fabric = subItemBom(subYarnLine("Cotton Yarn", "Y9", "1.1", null));

        List<MaterialLineResponse> lines = MaterialLines.of(bom, ORDER_QTY, lookup("S1", fabric));

        assertThat(lines).extracting(MaterialLineResponse::material,
                        MaterialLineResponse::reqdQty, MaterialLineResponse::level)
                .containsExactly(
                        tuple3("Duck Fabric", "264.0000", 0),
                        tuple3("Cotton Yarn", "290.4000", 1));
        // the child says what it is made for, so a screen can indent it under the fabric
        assertThat(lines.get(1).parent()).isEqualTo("Duck Fabric");
        assertThat(lines.get(1).parentUid()).isEqualTo("S1");
    }

    @Test
    void wasteCompoundsDownTheLevels() {
        Bom bom = bom(subItemLine("Duck Fabric", "S1", "0.22", "5"));
        SubItemBom fabric = subItemBom(subYarnLine("Cotton Yarn", "Y9", "1.1", "10"));

        List<MaterialLineResponse> lines = MaterialLines.of(bom, ORDER_QTY, lookup("S1", fabric));

        // 0.22 x 1200 x 1.05 = 277.2 of the fabric; 1.1 x 277.2 x 1.10 = 335.412 of the yarn
        assertThat(lines).extracting(MaterialLineResponse::reqdQty)
                .containsExactly(new BigDecimal("277.2000"), new BigDecimal("335.4120"));
    }

    @Test
    void keepsOpeningSubItemsAsFarDownAsTheyGo() {
        Bom bom = bom(subItemLine("Panel", "S1", "2", null));
        SubItemBom panel = subItemBom(subSubItemLine("Tape", "S2", "3", null));
        SubItemBom tape = subItemBom(subYarnLine("Filament", "Y9", "0.5", null));

        List<MaterialLineResponse> lines =
                MaterialLines.of(bom, ORDER_QTY, lookup("S1", panel, "S2", tape));

        // 2 x 1200 panels, 3 tapes each, half a unit of filament per tape
        assertThat(lines).extracting(MaterialLineResponse::material,
                        MaterialLineResponse::reqdQty, MaterialLineResponse::level)
                .containsExactly(
                        tuple3("Panel", "2400.0000", 0),
                        tuple3("Tape", "7200.0000", 1),
                        tuple3("Filament", "3600.0000", 2));
    }

    @Test
    void leavesSubItemsClosedWhenNoLookupIsGiven() {
        Bom bom = bom(subItemLine("Duck Fabric", "S1", "0.22", null));

        List<MaterialLineResponse> lines = MaterialLines.of(bom, ORDER_QTY);

        assertThat(lines).extracting(MaterialLineResponse::material).containsExactly("Duck Fabric");
    }

    @Test
    void leavesASubItemClosedWhenItsOwnBomWasNeverApproved() {
        Bom bom = bom(subItemLine("Duck Fabric", "S1", "0.22", null));
        SubItemBom fabric = new SubItemBom();
        fabric.setStatus(false);

        List<MaterialLineResponse> lines = MaterialLines.of(bom, ORDER_QTY, lookup("S1", fabric));

        // the fabric is still needed, there is just nothing known about how it is made
        assertThat(lines).extracting(MaterialLineResponse::material).containsExactly("Duck Fabric");
    }

    @Test
    void leavesASubItemClosedWhenItHasNoBom() {
        Bom bom = bom(subItemLine("Zip", "S1", "1", null));

        List<MaterialLineResponse> lines = MaterialLines.of(bom, ORDER_QTY, noSubItemBoms());

        assertThat(lines).extracting(MaterialLineResponse::material).containsExactly("Zip");
    }

    // ---------------------------------------------------------------- the loop

    @Test
    void stopsRatherThanGoingRoundALoopForEver() {
        Bom bom = bom(subItemLine("A", "S1", "1", null));
        SubItemBom a = subItemBom(subSubItemLine("B", "S2", "1", null));
        SubItemBom b = subItemBom(subSubItemLine("A", "S1", "1", null));

        List<MaterialLineResponse> lines =
                MaterialLines.of(bom, ORDER_QTY, lookup("S1", a, "S2", b));

        // A, then B under it, then A again - listed as a requirement but not opened a second time
        assertThat(lines).extracting(MaterialLineResponse::material,
                        MaterialLineResponse::level)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("A", 0),
                        org.assertj.core.groups.Tuple.tuple("B", 1),
                        org.assertj.core.groups.Tuple.tuple("A", 2));
    }

    @Test
    void opensTheSameSubItemTwiceWhenItIsOnTwoBranchesRatherThanInALoop() {
        Bom bom = bom(subItemLine("Panel", "S1", "1", null),
                subItemLine("Tape", "S2", "1", null));
        SubItemBom panel = subItemBom(subSubItemLine("Tape", "S2", "2", null));
        SubItemBom tape = subItemBom(subYarnLine("Filament", "Y9", "1", null));

        List<MaterialLineResponse> lines =
                MaterialLines.of(bom, ORDER_QTY, lookup("S1", panel, "S2", tape));

        // the tape is reached twice - under the panel and on its own - and opened both times
        assertThat(lines).extracting(MaterialLineResponse::material, MaterialLineResponse::level)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("Panel", 0),
                        org.assertj.core.groups.Tuple.tuple("Tape", 1),
                        org.assertj.core.groups.Tuple.tuple("Filament", 2),
                        org.assertj.core.groups.Tuple.tuple("Tape", 0),
                        org.assertj.core.groups.Tuple.tuple("Filament", 1));
    }

    // ---------------------------------------------------------------- the sum on its own

    @Test
    void requiredIsTheQuantityTimesThePiecesPlusWaste() {
        assertThat(MaterialLines.required(new BigDecimal("0.05"), new BigDecimal("5"), ORDER_QTY))
                .isEqualTo(new BigDecimal("63.0000"));
        assertThat(MaterialLines.required(new BigDecimal("0.05"), null, ORDER_QTY))
                .isEqualTo(new BigDecimal("60.0000"));
        assertThat(MaterialLines.required(null, null, ORDER_QTY))
                .isEqualTo(new BigDecimal("0.0000"));
    }

    // ---------------------------------------------------------------- building the fixtures

    private static Bom bom(BomApprovedLine... lines) {
        Bom bom = new Bom();
        bom.setStatus(true);
        bom.replaceApprovedLines(new ArrayList<>(List.of(lines)));
        return bom;
    }

    private static SubItemBom subItemBom(SubItemBomApprovedLine... lines) {
        SubItemBom bom = new SubItemBom();
        bom.setStatus(true);
        bom.replaceApprovedLines(new ArrayList<>(List.of(lines)));
        return bom;
    }

    private static BomApprovedLine yarnLine(String name, String uid, String qty, String waste) {
        return bomLine("YARN", name, uid, qty, waste);
    }

    private static BomApprovedLine subItemLine(String name, String uid, String qty, String waste) {
        return bomLine("SUB_ITEM", name, uid, qty, waste);
    }

    private static BomApprovedLine accessoryLine(String name, String uid, String qty, String waste) {
        return bomLine("ACCESSORIES", name, uid, qty, waste);
    }

    private static BomApprovedLine bomLine(String type, String name, String uid, String qty,
                                           String waste) {
        BomApprovedLine line = new BomApprovedLine();
        line.setMaterialType(type);
        line.setMaterialName(name);
        line.setMaterialUid(uid);
        line.setUnitQty(new BigDecimal(qty));
        line.setWaste(waste == null ? null : new BigDecimal(waste));
        return line;
    }

    private static SubItemBomApprovedLine subYarnLine(String name, String uid, String qty,
                                                      String waste) {
        return subLine("YARN", name, uid, qty, waste);
    }

    private static SubItemBomApprovedLine subSubItemLine(String name, String uid, String qty,
                                                         String waste) {
        return subLine("SUB_ITEM", name, uid, qty, waste);
    }

    private static SubItemBomApprovedLine subLine(String type, String name, String uid, String qty,
                                                  String waste) {
        SubItemBomApprovedLine line = new SubItemBomApprovedLine();
        line.setMaterialType(type);
        line.setMaterialName(name);
        line.setMaterialUid(uid);
        line.setUnitQty(new BigDecimal(qty));
        line.setWaste(waste == null ? null : new BigDecimal(waste));
        return line;
    }

    private static Function<String, SubItemBom> noSubItemBoms() {
        return uid -> null;
    }

    /** A lookup over pairs of sub item uid and the BOM that sub item is made to. */
    private static Function<String, SubItemBom> lookup(Object... pairs) {
        Map<String, SubItemBom> boms = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            boms.put((String) pairs[i], (SubItemBom) pairs[i + 1]);
        }
        return boms::get;
    }

    private static org.assertj.core.groups.Tuple tuple3(String material, String reqdQty, int level) {
        return org.assertj.core.groups.Tuple.tuple(material, new BigDecimal(reqdQty), level);
    }
}
