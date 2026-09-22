package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.CustomAbstractPersistable;
import com.github.f4b6a3.ulid.UlidCreator;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * One create, update or delete on a master record. Rows are never updated or deleted by the code.
 * <p>
 * The user who made the change is stored as plain text, not as a foreign key, so the log keeps
 * working - and keeps the name as it was at the time - even after that user is deleted or renamed.
 */
@Entity
@Table(name = "audit_log")
@Getter
@Setter
@NoArgsConstructor
public class AuditLog extends CustomAbstractPersistable<Long> {

    @Column(nullable = false, unique = true, updatable = false, length = 64)
    private String uid;

    // the master that was changed, e.g. User, Department, Role, Buyer
    @Column(nullable = false, length = 50)
    private String entityType;

    @Column(nullable = false, length = 64)
    private String entityUid;

    // readable label of the record, e.g. the username or the department name
    @Column(length = 200)
    private String entityName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private AuditAction action;

    // PENDING until the audited change is committed; an entry stuck on PENDING means it never was
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private AuditStatus status = AuditStatus.PENDING;

    // empty for CREATE and DELETE: there the action itself is the whole story
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "audit_log_change", joinColumns = @JoinColumn(name = "audit_log_id"))
    private List<AuditChange> changes = new ArrayList<>();

    // null when the change was made at startup, before anyone logged in
    @Column(length = 64)
    private String performedByUid;

    @Column(length = 100)
    private String performedByName;

    @Column(length = 64)
    private String performedByLoginId;

    @Column(nullable = false)
    private LocalDateTime performedAt;

    @PrePersist
    private void preCreate() {
        uid = UlidCreator.getUlid().toString();
        performedAt = LocalDateTime.now();
    }
}
