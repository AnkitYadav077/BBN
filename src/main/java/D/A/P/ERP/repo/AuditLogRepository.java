package D.A.P.ERP.repo;

import D.A.P.ERP.entity.AuditAction;
import D.A.P.ERP.entity.AuditLog;
import D.A.P.ERP.entity.AuditStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    /**
     * Newest first. A null filter means "any value" for that field.
     */
    @EntityGraph(attributePaths = "changes")
    @Query("""
            select log from AuditLog log
            where (:entityType is null or lower(log.entityType) = lower(:entityType))
              and (:entityUid is null or log.entityUid = :entityUid)
              and (:action is null or log.action = :action)
              and (:status is null or log.status = :status)
              and (:performedByUid is null or log.performedByUid = :performedByUid)
              and (:from is null or log.performedAt >= :from)
              and (:to is null or log.performedAt <= :to)
            order by log.performedAt desc, log.id desc
            """)
    List<AuditLog> search(@Param("entityType") String entityType,
                          @Param("entityUid") String entityUid,
                          @Param("action") AuditAction action,
                          @Param("status") AuditStatus status,
                          @Param("performedByUid") String performedByUid,
                          @Param("from") LocalDateTime from,
                          @Param("to") LocalDateTime to,
                          Pageable pageable);
}
