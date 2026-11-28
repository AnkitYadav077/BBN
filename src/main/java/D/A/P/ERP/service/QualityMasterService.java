package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.QualityMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.QualityMasterMapper;
import D.A.P.ERP.payload.request.QualityMasterCreateRequest;
import D.A.P.ERP.payload.request.QualityMasterUpdateRequest;
import D.A.P.ERP.payload.response.QualityMasterResponse;
import D.A.P.ERP.repo.ItemMasterRepository;
import D.A.P.ERP.repo.QualityMasterRepository;
import D.A.P.ERP.payload.request.BulkUpdateItem;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class QualityMasterService extends BaseService {

    private static final String RESOURCE = "Quality";

    private final QualityMasterRepository qualityRepository;
    private final ItemMasterRepository itemMasterRepository;
    private final QualityMasterMapper qualityMapper;
    private final AuditService auditService;

    @Transactional
    public QualityMasterResponse create(QualityMasterCreateRequest request) {
        String qualityName = normalize(request.qualityName());
        validateUniqueQualityName(qualityName);

        QualityMaster quality = new QualityMaster();
        quality.setQualityName(qualityName);
        // a quality is active unless it is explicitly created switched off
        quality.setStatus(!Boolean.FALSE.equals(request.status()));

        QualityMaster saved = qualityRepository.save(quality);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getQualityName());
        log.info("Quality created: uid={}, qualityName={}", saved.getUid(), saved.getQualityName());

        return qualityMapper.toResponse(saved);
    }

    public QualityMasterResponse getByUid(String uid) {
        QualityMaster quality = findByUid(uid);
        log.info("Quality fetched: uid={}", uid);

        return qualityMapper.toResponse(quality);
    }

    public List<QualityMasterResponse> getAll() {
        List<QualityMaster> qualitys = qualityRepository.findAll();
        log.info("All qualities fetched: count={}", qualitys.size());

        return qualityMapper.toResponseList(qualitys);
    }

    @Transactional
    public QualityMasterResponse updateByUid(String uid, QualityMasterUpdateRequest request) {
        QualityMaster quality = findByUid(uid);
        List<AuditChange> changes = new ArrayList<>();

        if (request.qualityName() != null) {
            String oldName = quality.getQualityName();
            String newName = normalize(request.qualityName());
            if (!newName.equals(oldName)) {
                // a rename that only changes case still belongs to this row, so it is not a duplicate
                if (!newName.equalsIgnoreCase(oldName)) {
                    validateUniqueQualityName(newName);
                }
                changes.add(new AuditChange("qualityName", oldName, newName));
                quality.setQualityName(newName);
            }
        }
        if (request.status() != null && request.status() != quality.isStatus()) {
            changes.add(new AuditChange("status", quality.isStatus(), request.status()));
            quality.setStatus(request.status());
        }
        if (changes.isEmpty()) {
            return qualityMapper.toResponse(quality);
        }

        auditService.recordUpdate(RESOURCE, uid, quality.getQualityName(), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        QualityMaster updated = qualityRepository.saveAndFlush(quality);
        log.info("Quality updated: uid={}, qualityName={}, changedFields={}", uid, updated.getQualityName(),
                changes.stream().map(AuditChange::getFieldName).toList());

        return qualityMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        QualityMaster quality = findByUid(uid);
        if (itemMasterRepository.existsByQuality(quality)) {
            throw new BadRequestException("Cannot delete quality " + quality.getQualityName()
                    + " because items use it; switch it off instead");
        }

        auditService.recordDelete(RESOURCE, uid, quality.getQualityName());
        qualityRepository.delete(quality);
        log.info("Quality deleted: uid={}, qualityName={}", uid, quality.getQualityName());
    }

    /**
     * The quality with this uid, or a 404. Also how the item master resolves its link.
     */
    public QualityMaster findByUid(String uid) {
        return qualityRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private void validateUniqueQualityName(String qualityName) {
        if (qualityRepository.existsByQualityNameIgnoreCase(qualityName)) {
            throw new DuplicateResourceException(RESOURCE, "qualityName", qualityName);
        }
    }

    // bulk: the single create / update / delete, row by row, in one transaction - all rows or none

    @Transactional
    public List<QualityMasterResponse> createAll(List<QualityMasterCreateRequest> rows) {
        // nothing unique may repeat inside the request; checked before anything is saved
        Bulk.requireNoRepeats(rows, Bulk.field("qualityName", QualityMasterCreateRequest::qualityName));
        List<QualityMasterResponse> saved = Bulk.create(rows, this::create);
        log.info("Quality bulk created: count={}", saved.size());
        return saved;
    }

    @Transactional
    public List<QualityMasterResponse> updateAll(List<BulkUpdateItem<QualityMasterUpdateRequest>> rows) {
        Bulk.requireNoRepeatsInUpdates(rows, Bulk.field("qualityName", QualityMasterUpdateRequest::qualityName));
        List<QualityMasterResponse> saved = Bulk.update(rows, this::updateByUid);
        log.info("Quality bulk updated: count={}", saved.size());
        return saved;
    }

    @Transactional
    public int deleteAll(List<String> uids) {
        int deleted = Bulk.delete(uids, this::deleteByUid);
        log.info("Quality bulk deleted: count={}", deleted);
        return deleted;
    }
}
