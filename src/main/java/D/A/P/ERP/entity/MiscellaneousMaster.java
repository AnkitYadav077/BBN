package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One miscellaneous item: anything that does not belong to the other masters.
 * <p>
 * The name and its links together are unique, not the name on its own, so the same name can be
 * used again as long as something else about the row differs. The status is left out of that:
 * switching a row off does not free its name.
 */
@Entity
@Table(name = "miscellaneous_master",
        uniqueConstraints = @UniqueConstraint(name = "uk_miscellaneous_master",
                columnNames = {"item_name", "size_id", "colour_id"}))
@Getter
@Setter
@NoArgsConstructor
public class MiscellaneousMaster extends BaseEntity {

    // stored as typed but trimmed
    @Column(nullable = false, length = 150)
    private String itemName;

    // optional: a row does not have to name one
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "size_id")
    private SizeMaster size;

    // optional: a row does not have to name one
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "colour_id")
    private ColourMaster colour;
}
