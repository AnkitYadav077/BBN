package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditLog;
import D.A.P.ERP.entity.AuditStatus;
import D.A.P.ERP.repo.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes audit rows in their own transaction, separate from the change being audited.
 * That is what makes the status meaningful: when the change is rolled back, its row survives
 * and stays {@link AuditStatus#PENDING} instead of disappearing with it.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditWriter {

    private final AuditLogRepository auditLogRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AuditLog savePending(AuditLog entry) {
        entry.setStatus(AuditStatus.PENDING);
        return auditLogRepository.save(entry);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markDone(Long id) {
        auditLogRepository.findById(id).ifPresentOrElse(
                entry -> {
                    entry.setStatus(AuditStatus.DONE);
                    auditLogRepository.save(entry);
                },
                () -> log.warn("Audit entry {} disappeared before it could be marked done", id));
    }
}
