package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "role_master")
@Getter
@Setter
@NoArgsConstructor
public class RoleMaster extends BaseEntity {

    // both created at startup; the code checks these names for permissions, so they cannot be renamed or deleted
    public static final String SUPER_ADMIN = "SUPER_ADMIN";
    public static final String ADMIN = "ADMIN";

    // always stored in upper case with underscores, e.g. "Store Manager" is saved as STORE_MANAGER
    @Column(nullable = false, unique = true, length = 50)
    private String roleName;
}
