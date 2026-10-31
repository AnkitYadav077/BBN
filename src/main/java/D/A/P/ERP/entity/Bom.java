package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import D.A.P.ERP.enums.BomType;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
 * One bill of material for one SKU: everything that goes into making it, in three lists - the
 * yarns, the sub items and the accessories.
 * <p>
 * A SKU can have a BOM of each {@link BomType}, so four at most. That cap is the unique
 * constraint on (sku, type) together with the enum having four values; nothing counts rows.
 * <p>
 * All three lists are optional and independent. A BOM with only yarns is a BOM, and the other
 * two lists can be filled in later without touching it.
 */
@Entity
@Table(name = "bom",
        uniqueConstraints = @UniqueConstraint(name = "uk_bom_sku_type", columnNames = {"sku_id", "type"}))
@Getter
@Setter
@NoArgsConstructor
public class Bom extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sku_id", nullable = false)
    private SKUMaster sku;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 1)
    private BomType type;

    /**
     * A new BOM starts unapproved. An admin or super admin approves it, and it can be switched
     * back if it needs more work.
     */
    @Column(nullable = false)
    private boolean status;

    @Column(length = 500)
    private String remarks;

    /**
     * The yarn lines. They belong to the BOM: saving it saves them, deleting it deletes them,
     * and a line dropped from the list is deleted too. The other two lists work the same way.
     */
    @OneToMany(mappedBy = "bom", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    @BatchSize(size = 50)
    private List<BomYarn> yarns = new ArrayList<>();

    @OneToMany(mappedBy = "bom", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    @BatchSize(size = 50)
    private List<BomSubItem> subItems = new ArrayList<>();

    @OneToMany(mappedBy = "bom", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    @BatchSize(size = 50)
    private List<BomAccessory> accessories = new ArrayList<>();

    /**
     * The three lists as they stood when this BOM was last approved, flattened into one.
     * Material requirements read these rather than the live lines, so an edit cannot change what
     * a placed order needs until it has been approved. Rebuilt from scratch on every approval.
     */
    @OneToMany(mappedBy = "bom", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lineOrder, id")
    @BatchSize(size = 50)
    private List<BomApprovedLine> approvedLines = new ArrayList<>();

    /**
     * Throws away what was approved and copies the live lines in their place.
     */
    public void replaceApprovedLines(List<BomApprovedLine> lines) {
        approvedLines.forEach(line -> line.setBom(null));
        approvedLines.clear();
        lines.forEach(line -> {
            line.setBom(this);
            approvedLines.add(line);
        });
    }

    public void addYarn(BomYarn line) {
        line.setBom(this);
        yarns.add(line);
    }

    public void removeYarn(BomYarn line) {
        yarns.remove(line);
        line.setBom(null);
    }

    public void addSubItem(BomSubItem line) {
        line.setBom(this);
        subItems.add(line);
    }

    public void removeSubItem(BomSubItem line) {
        subItems.remove(line);
        line.setBom(null);
    }

    public void addAccessory(BomAccessory line) {
        line.setBom(this);
        accessories.add(line);
    }

    public void removeAccessory(BomAccessory line) {
        accessories.remove(line);
        line.setBom(null);
    }
}
