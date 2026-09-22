package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditAction;
import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.AuditLog;
import D.A.P.ERP.entity.AuditStatus;
import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.mapper.AuditLogMapper;
import D.A.P.ERP.payload.response.AuditLogResponse;
import D.A.P.ERP.repo.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Writes and reads the audit log.
 * <p>
 * Writing joins the caller's transaction on purpose: if the change is rolled back, its entry is
 * rolled back with it, so the log only ever shows changes that really happened. Every entry is
 * therefore {@link AuditStatus#DONE}; {@link AuditStatus#PENDING} is reserved for the approval
 * flow, where a change will wait for an admin to accept it.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuditService extends BaseService {

    // password values are never stored, only the fact that the password changed
    public static final String HIDDEN_VALUE = "********";

    private final AuditLogRepository auditLogRepository;
    private final AuditLogMapper auditLogMapper;

    @Transactional
    public void recordCreate(String entityType, String entityUid, String entityName) {
        record(entityType, entityUid, entityName, AuditAction.CREATE, List.of());
    }

    @Transactional
    public void recordUpdate(String entityType, String entityUid, String entityName, List<AuditChange> changes) {
        if (changes.isEmpty()) {
            return;
        }
        record(entityType, entityUid, entityName, AuditAction.UPDATE, changes);
    }

    @Transactional
    public void recordDelete(String entityType, String entityUid, String entityName) {
        record(entityType, entityUid, entityName, AuditAction.DELETE, List.of());
    }

    public List<AuditLogResponse> search(String entityType, String entityUid, String action, String status,
                                         String performedByUid, LocalDateTime from, LocalDateTime to, int limit) {
        List<AuditLog> logs = auditLogRepository.search(entityType, entityUid, parseAction(action),
                parseStatus(status), performedByUid, from, to, PageRequest.of(0, limit));
        log.info("Audit log fetched: count={}, entityType={}, entityUid={}, action={}, status={}, performedByUid={}",
                logs.size(), entityType, entityUid, action, status, performedByUid);

        return auditLogMapper.toResponseList(logs);
    }

    private void record(String entityType, String entityUid, String entityName,
                        AuditAction action, List<AuditChange> changes) {
        AuditLog entry = new AuditLog();
        entry.setEntityType(entityType);
        entry.setEntityUid(entityUid);
        entry.setEntityName(entityName);
        entry.setAction(action);
        entry.setStatus(AuditStatus.DONE);
        entry.getChanges().addAll(changes);

        UserMaster actor = getCurrentUser();
        if (actor != null) {
            entry.setPerformedByUid(actor.getUid());
            entry.setPerformedByName(actor.getUsername());
            entry.setPerformedByLoginId(actor.getLoginId());
        }

        auditLogRepository.save(entry);
    }

    private static AuditAction parseAction(String action) {
        return parseEnum(AuditAction.class, action, "action must be one of CREATE, UPDATE, DELETE");
    }

    private static AuditStatus parseStatus(String status) {
        return parseEnum(AuditStatus.class, status, "status must be one of PENDING, DONE");
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String value, String message) {
        if (value == null) {
            return null;
        }
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException(message);
        }
    }
}
