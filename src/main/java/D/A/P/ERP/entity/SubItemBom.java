package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

import java.util.ArrayList;
import java.util.List;

/**
 * The bill of material of a sub item: what goes into making the sub item itself.
 * <p>
 * Sub items are not always bought in - many are made in the factory out of yarn and out of
 * smaller sub items. When one is, this is what says so, and a SKU's BOM that names the sub item
 * is made of this in turn: ordering 1200 cushions needs 264 Kg of duck fabric, and that fabric
 * needs its own yarn. Material requirements walk the whole way down.
 * <p>
 * A sub item has <strong>one</strong> BOM, not four. There is no A to D here: the types on a
 * SKU's BOM are there so an order line can pick between ways of making the same SKU, and a sub
 * item is not ordered. The unique index on the sub item is what holds that to one.
 * <p>
 * Two kinds of line, no accessories: yarn, and other sub items.
 */
@Entity
@Table(name = "sub_item_bom",
        uniqueConstraints = @UniqueConstraint(name = "uk_sub_item_bom_sub_item",
                columnNames = {"sub_item_id"}))
@Getter
@Setter
@NoArgsConstructor
public class SubItemBom extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sub_item_id", nullable = false)
    private SubItemMaster subItem;

    /**
     * A new BOM starts unapproved. An admin or super admin approves it, and it can be switched
     * back if it needs more work. Until it is approved, material requirements read the copy taken
     * at its last approval - and nothing at all if it has never been approved.
     */
    @Column(nullable = false)
    private boolean status;

    @Column(length = 500)
    private String remarks;

    /**
     * The yarn lines. They belong to the BOM: saving it saves them, deleting it deletes them, and
     * a line dropped from the list is deleted too. The sub item lines work the same way.
     */
    @OneToMany(mappedBy = "bom", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    @BatchSize(size = 50)
    private List<SubItemBomYarn> yarns = new ArrayList<>();

    @OneToMany(mappedBy = "bom", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    @BatchSize(size = 50)
    private List<SubItemBomSubItem> subItems = new ArrayList<>();

    /**
     * Both lists as they stood when this BOM was last approved, flattened into one. Material
     * requirements read these rather than the live lines, so an edit cannot change what a placed
     * order needs until it has been approved. Rebuilt from scratch on every approval.
     */
    @OneToMany(mappedBy = "bom", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lineOrder, id")
    @BatchSize(size = 50)
    private List<SubItemBomApprovedLine> approvedLines = new ArrayList<>();

    /**
     * Throws away what was approved and copies the live lines in their place.
     */
    public void replaceApprovedLines(List<SubItemBomApprovedLine> lines) {
        approvedLines.forEach(line -> line.setBom(null));
        approvedLines.clear();
        lines.forEach(line -> {
            line.setBom(this);
            approvedLines.add(line);
        });
    }

    public void addYarn(SubItemBomYarn line) {
        line.setBom(this);
        yarns.add(line);
    }

    public void removeYarn(SubItemBomYarn line) {
        yarns.remove(line);
        line.setBom(null);
    }

    public void addSubItem(SubItemBomSubItem line) {
        line.setBom(this);
        subItems.add(line);
    }

    public void removeSubItem(SubItemBomSubItem line) {
        subItems.remove(line);
        line.setBom(null);
    }
}
