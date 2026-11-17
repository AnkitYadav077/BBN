package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;

/**
 * A production stage, e.g. Cutting or Stitching. Which stages a SKU goes through, and in what
 * order, is kept on {@link SkuPstage}.
 */
@Entity
@Table(name = "pstage_master")
// a stage is read through a lazy link from every SKU stage row and every production order line;
// batching turns one query per stage into one for the lot
@BatchSize(size = 100)
@Getter
@Setter
@NoArgsConstructor
public class PStageMaster extends BaseEntity {

    // stored as typed but trimmed; two stages cannot differ only by case
    @Column(nullable = false, unique = true, length = 100)
    private String pstageName;
}
