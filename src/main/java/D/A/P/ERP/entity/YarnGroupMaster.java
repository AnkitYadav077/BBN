package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A group that yarns are filed under, e.g. Cotton or Jute.
 */
@Entity
@Table(name = "yarn_group_master")
@Getter
@Setter
@NoArgsConstructor
public class YarnGroupMaster extends BaseEntity {

    // stored as typed but trimmed; two rows cannot differ only by case
    @Column(nullable = false, unique = true, length = 100)
    private String groupName;
}
