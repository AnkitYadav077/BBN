package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.QualityMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.QualityMasterMapper;
import D.A.P.ERP.payload.request.QualityMasterRequest;
import D.A.P.ERP.payload.response.QualityMasterResponse;
import D.A.P.ERP.repo.AccessoriesMasterRepository;
import D.A.P.ERP.repo.QualityMasterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class QualityMasterService extends BaseService {

    private static final String RESOURCE = "Quality";

    private final QualityMasterRepository qualityMasterRepository;
    private final AccessoriesMasterRepository accessoriesMasterRepository;
    private final QualityMasterMapper qualityMasterMapper;
    private final AuditService auditService;

    @Transactional
    public QualityMasterResponse create(QualityMasterRequest request) {
        String name = normalize(request.qualityName());
        validateUniqueName(name);

        QualityMaster entity = new QualityMaster();
        entity.setQualityName(name);

        QualityMaster saved = qualityMasterRepository.save(entity);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getQualityName());
        log.info("Quality created: uid={}, qualityName={}", saved.getUid(), saved.getQualityName());

        return qualityMasterMapper.toResponse(saved);
    }

    public QualityMasterResponse getByUid(String uid) {
        QualityMaster entity = findByUid(uid);
        log.info("Quality fetched: uid={}", uid);

        return qualityMasterMapper.toResponse(entity);
    }

    public List<QualityMasterResponse> getAll() {
        List<QualityMaster> all = qualityMasterRepository.findAll();
        log.info("All qualities fetched: count={}", all.size());

        return qualityMasterMapper.toResponseList(all);
    }

    @Transactional
    public QualityMasterResponse updateByUid(String uid, QualityMasterRequest request) {
        QualityMaster entity = findByUid(uid);

        String oldName = entity.getQualityName();
        String newName = normalize(request.qualityName());
        if (newName.equals(oldName)) {
            return qualityMasterMapper.toResponse(entity);
        }
        // a rename that only changes case still belongs to this row, so it is not a duplicate
        if (!newName.equalsIgnoreCase(oldName)) {
            validateUniqueName(newName);
        }

        entity.setQualityName(newName);
        auditService.recordUpdate(RESOURCE, uid, newName, List.of(new AuditChange("qualityName", oldName, newName)));

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        QualityMaster updated = qualityMasterRepository.saveAndFlush(entity);
        log.info("Quality updated: uid={}, qualityName {} -> {}", uid, oldName, newName);

        return qualityMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        QualityMaster entity = findByUid(uid);
        if (accessoriesMasterRepository.existsByQuality(entity)) {
            throw new BadRequestException("Cannot delete quality " + entity.getQualityName()
                    + " because accessories use it");
        }

        auditService.recordDelete(RESOURCE, uid, entity.getQualityName());
        qualityMasterRepository.delete(entity);
        log.info("Quality deleted: uid={}, qualityName={}", uid, entity.getQualityName());
    }

    private QualityMaster findByUid(String uid) {
        return qualityMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private void validateUniqueName(String name) {
        if (qualityMasterRepository.existsByQualityNameIgnoreCase(name)) {
            throw new DuplicateResourceException(RESOURCE, "qualityName", name);
        }
    }

    // "  hand   loom " -> "hand loom"
    private static String normalize(String name) {
        return name.trim().replaceAll("\\s+", " ");
    }
}
