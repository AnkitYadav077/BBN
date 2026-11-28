package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.SizeMasterMapper;
import D.A.P.ERP.payload.request.SizeMasterCreateRequest;
import D.A.P.ERP.payload.request.SizeMasterUpdateRequest;
import D.A.P.ERP.payload.response.SizeMasterResponse;
import D.A.P.ERP.repo.ItemMasterRepository;
import D.A.P.ERP.repo.SizeMasterRepository;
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
public class SizeMasterService extends BaseService {

    private static final String RESOURCE = "Size";

    private final SizeMasterRepository sizeRepository;
    private final ItemMasterRepository itemMasterRepository;
    private final UnitMasterService unitMasterService;
    private final SizeMasterMapper sizeMapper;
    private final AuditService auditService;

    @Transactional
    public SizeMasterResponse create(SizeMasterCreateRequest request) {
        String sizeName = normalize(request.sizeName());
        validateUniqueSizeName(sizeName);

        SizeMaster size = sizeMapper.toEntity(request);
        size.setSizeName(sizeName);
        size.setUnit(findOrNull(request.unitUid(), unitMasterService::findByUid));
        // a size is active unless it is explicitly created switched off
        size.setStatus(!Boolean.FALSE.equals(request.status()));

        SizeMaster saved = sizeRepository.save(size);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getSizeName());
        log.info("Size created: uid={}, sizeName={}", saved.getUid(), saved.getSizeName());

        return sizeMapper.toResponse(saved);
    }

    public SizeMasterResponse getByUid(String uid) {
        SizeMaster size = findByUid(uid);
        log.info("Size fetched: uid={}", uid);

        return sizeMapper.toResponse(size);
    }

    public List<SizeMasterResponse> getAll() {
        List<SizeMaster> sizes = sizeRepository.findAll();
        log.info("All sizes fetched: count={}", sizes.size());

        return sizeMapper.toResponseList(sizes);
    }

    @Transactional
    public SizeMasterResponse updateByUid(String uid, SizeMasterUpdateRequest request) {
        SizeMaster size = findByUid(uid);
        List<AuditChange> changes = new ArrayList<>();

        if (request.sizeName() != null) {
            String oldName = size.getSizeName();
            String newName = normalize(request.sizeName());
            if (!newName.equals(oldName)) {
                // a rename that only changes case still belongs to this row, so it is not a duplicate
                if (!newName.equalsIgnoreCase(oldName)) {
                    validateUniqueSizeName(newName);
                }
                changes.add(new AuditChange("sizeName", oldName, newName));
                size.setSizeName(newName);
            }
        }
        applyValue("length", request.length(), size.getLength(), size::setLength, changes);
        applyValue("width", request.width(), size.getWidth(), size::setWidth, changes);
        applyValue("height", request.height(), size.getHeight(), size::setHeight, changes);
        applyLink("unit", request.unitUid(), size.getUnit(), UnitMaster::getUid, UnitMaster::getUnitName,
                unitMasterService::findByUid, size::setUnit, changes);
        applyValue("status", request.status(), size.isStatus(), size::setStatus, changes);
        if (changes.isEmpty()) {
            return sizeMapper.toResponse(size);
        }

        auditService.recordUpdate(RESOURCE, uid, size.getSizeName(), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        SizeMaster updated = sizeRepository.saveAndFlush(size);
        log.info("Size updated: uid={}, sizeName={}, changedFields={}", uid, updated.getSizeName(),
                changes.stream().map(AuditChange::getFieldName).toList());

        return sizeMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        SizeMaster size = findByUid(uid);
        if (itemMasterRepository.existsBySize(size)) {
            throw new BadRequestException("Cannot delete size " + size.getSizeName()
                    + " because items use it; switch it off instead");
        }

        auditService.recordDelete(RESOURCE, uid, size.getSizeName());
        sizeRepository.delete(size);
        log.info("Size deleted: uid={}, sizeName={}", uid, size.getSizeName());
    }

    /**
     * The size with this uid, or a 404. Also how the item master resolves its link.
     */
    public SizeMaster findByUid(String uid) {
        return sizeRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private void validateUniqueSizeName(String sizeName) {
        if (sizeRepository.existsBySizeNameIgnoreCase(sizeName)) {
            throw new DuplicateResourceException(RESOURCE, "sizeName", sizeName);
        }
    }

    // bulk: the single create / update / delete, row by row, in one transaction - all rows or none

    @Transactional
    public List<SizeMasterResponse> createAll(List<SizeMasterCreateRequest> rows) {
        // nothing unique may repeat inside the request; checked before anything is saved
        Bulk.requireNoRepeats(rows, Bulk.field("sizeName", SizeMasterCreateRequest::sizeName));
        List<SizeMasterResponse> saved = Bulk.create(rows, this::create);
        log.info("Size bulk created: count={}", saved.size());
        return saved;
    }

    @Transactional
    public List<SizeMasterResponse> updateAll(List<BulkUpdateItem<SizeMasterUpdateRequest>> rows) {
        Bulk.requireNoRepeatsInUpdates(rows, Bulk.field("sizeName", SizeMasterUpdateRequest::sizeName));
        List<SizeMasterResponse> saved = Bulk.update(rows, this::updateByUid);
        log.info("Size bulk updated: count={}", saved.size());
        return saved;
    }

    @Transactional
    public int deleteAll(List<String> uids) {
        int deleted = Bulk.delete(uids, this::deleteByUid);
        log.info("Size bulk deleted: count={}", deleted);
        return deleted;
    }
}
