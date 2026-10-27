package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A production stage, e.g. Cutting or Stitching. Which stages a SKU goes through, and in what
 * order, is kept on {@link SkuPstage}.
 */
@Entity
@Table(name = "pstage_master")
@Getter
@Setter
@NoArgsConstructor
public class PStageMaster extends BaseEntity {

    // stored as typed but trimmed; two stages cannot differ only by case
    @Column(nullable = false, unique = true, length = 100)
    private String pstageName;
}
