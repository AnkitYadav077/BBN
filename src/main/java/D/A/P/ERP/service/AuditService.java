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
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Writes and reads the audit log.
 * <p>
 * Each entry is written as {@link AuditStatus#PENDING} in its own transaction and flipped to
 * {@link AuditStatus#DONE} once the audited change commits. If that change is rolled back, the
 * entry stays PENDING, so a failed attempt is still visible instead of vanishing.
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
    private final AuditWriter auditWriter;

    public void recordCreate(String entityType, String entityUid, String entityName) {
        record(entityType, entityUid, entityName, AuditAction.CREATE, List.of());
    }

    public void recordUpdate(String entityType, String entityUid, String entityName, List<AuditChange> changes) {
        if (changes.isEmpty()) {
            return;
        }
        record(entityType, entityUid, entityName, AuditAction.UPDATE, changes);
    }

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
        entry.getChanges().addAll(changes);

        UserMaster actor = getCurrentUser();
        if (actor != null) {
            entry.setPerformedByUid(actor.getUid());
            entry.setPerformedByName(actor.getUsername());
            entry.setPerformedByLoginId(actor.getLoginId());
        }

        Long id = auditWriter.savePending(entry).getId();
        markDoneWhenChangeCommits(id);
    }

    private void markDoneWhenChangeCommits(Long id) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            // no surrounding transaction to wait for, so the change is already final
            auditWriter.markDone(id);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                auditWriter.markDone(id);
            }
        });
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
