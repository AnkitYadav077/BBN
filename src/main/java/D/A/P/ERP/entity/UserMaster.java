package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import D.A.P.ERP.enums.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "user_master")
@Getter
@Setter
@NoArgsConstructor
public class UserMaster extends BaseEntity {

    @Column(nullable = false, length = 100)
    private String username;

    @Column(nullable = false, unique = true, length = 128)
    private String email;

    @Column(nullable = false, length = 32)
    @Enumerated(EnumType.STRING)
    private Role role;

    @Column(length = 100)
    private String unit;

    @Column(length = 100)
    private String department;

    @Column(unique = true, length = 15)
    private String phoneNo;

    @Column(nullable = false, unique = true, updatable = false, length = 64)
    private String loginId;

    @Column(nullable = false, length = 100)
    private String passwordHash;

    // tokens issued before this time are rejected; null if the password was never changed
    private Instant passwordChangedAt;

    // super admin or admin who created this user; null for the default super admin
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_admin_id", updatable = false)
    private UserMaster createdByAdmin;
}
