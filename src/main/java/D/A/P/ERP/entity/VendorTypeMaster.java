package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * What kind of thing a vendor supplies - yarn, dyeing, transport, and so on. The list is kept
 * here rather than fixed in code so it can be added to without a release.
 */
@Entity
@Table(name = "vendor_type_master")
@Getter
@Setter
@NoArgsConstructor
public class VendorTypeMaster extends BaseEntity {

    // stored as typed but trimmed; two rows cannot differ only by case
    @Column(nullable = false, unique = true, length = 100)
    private String vendorTypeName;
}
