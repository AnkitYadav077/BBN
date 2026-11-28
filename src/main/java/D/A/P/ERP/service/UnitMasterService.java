package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.UnitMasterMapper;
import D.A.P.ERP.payload.request.UnitMasterCreateRequest;
import D.A.P.ERP.payload.request.UnitMasterUpdateRequest;
import D.A.P.ERP.payload.response.UnitMasterResponse;
import D.A.P.ERP.repo.ItemMasterRepository;
import D.A.P.ERP.repo.SizeMasterRepository;
import D.A.P.ERP.repo.UnitMasterRepository;
import D.A.P.ERP.payload.request.BulkUpdateItem;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UnitMasterService extends BaseService {

    private static final String RESOURCE = "Unit";

    private final UnitMasterRepository unitRepository;
    private final SizeMasterRepository sizeMasterRepository;
    private final ItemMasterRepository itemMasterRepository;
    private final UnitMasterMapper unitMapper;
    private final AuditService auditService;

    @Transactional
    public UnitMasterResponse create(UnitMasterCreateRequest request) {
        String unitName = normalize(request.unitName());
        String code = normalizeCode(request.code());
        validateUniqueUnitName(unitName);
        validateUniqueCode(code);

        UnitMaster unit = new UnitMaster();
        unit.setUnitName(unitName);
        unit.setCode(code);
        // a unit is active unless it is explicitly created switched off
        unit.setStatus(!Boolean.FALSE.equals(request.status()));

        UnitMaster saved = unitRepository.save(unit);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getUnitName());
        log.info("Unit created: uid={}, unitName={}, code={}", saved.getUid(), saved.getUnitName(), saved.getCode());

        return unitMapper.toResponse(saved);
    }

    public UnitMasterResponse getByUid(String uid) {
        UnitMaster unit = findByUid(uid);
        log.info("Unit fetched: uid={}", uid);

        return unitMapper.toResponse(unit);
    }

    public List<UnitMasterResponse> getAll() {
        List<UnitMaster> units = unitRepository.findAll();
        log.info("All units fetched: count={}", units.size());

        return unitMapper.toResponseList(units);
    }

    @Transactional
    public UnitMasterResponse updateByUid(String uid, UnitMasterUpdateRequest request) {
        UnitMaster unit = findByUid(uid);
        List<AuditChange> changes = new ArrayList<>();

        if (request.unitName() != null) {
            String oldName = unit.getUnitName();
            String newName = normalize(request.unitName());
            if (!newName.equals(oldName)) {
                // a rename that only changes case still belongs to this row, so it is not a duplicate
                if (!newName.equalsIgnoreCase(oldName)) {
                    validateUniqueUnitName(newName);
                }
                changes.add(new AuditChange("unitName", oldName, newName));
                unit.setUnitName(newName);
            }
        }
        if (request.code() != null) {
            String oldCode = unit.getCode();
            String newCode = normalizeCode(request.code());
            // codes are stored upper case, so a difference here is a different code
            if (!newCode.equals(oldCode)) {
                validateUniqueCode(newCode);
                changes.add(new AuditChange("code", oldCode, newCode));
                unit.setCode(newCode);
            }
        }
        if (request.status() != null && request.status() != unit.isStatus()) {
            changes.add(new AuditChange("status", unit.isStatus(), request.status()));
            unit.setStatus(request.status());
        }
        if (changes.isEmpty()) {
            return unitMapper.toResponse(unit);
        }

        auditService.recordUpdate(RESOURCE, uid, unit.getUnitName(), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        UnitMaster updated = unitRepository.saveAndFlush(unit);
        log.info("Unit updated: uid={}, unitName={}, changedFields={}", uid, updated.getUnitName(),
                changes.stream().map(AuditChange::getFieldName).toList());

        return unitMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        UnitMaster unit = findByUid(uid);
        if (sizeMasterRepository.existsByUnit(unit)) {
            throw new BadRequestException("Cannot delete unit " + unit.getUnitName()
                    + " because sizes are measured in it; switch it off instead");
        }
        if (itemMasterRepository.existsByUnit(unit)) {
            throw new BadRequestException("Cannot delete unit " + unit.getUnitName()
                    + " because items use it; switch it off instead");
        }

        auditService.recordDelete(RESOURCE, uid, unit.getUnitName());
        unitRepository.delete(unit);
        log.info("Unit deleted: uid={}, unitName={}", uid, unit.getUnitName());
    }

    /**
     * The unit with this uid, or a 404. Also how the size and item masters resolve their link.
     */
    public UnitMaster findByUid(String uid) {
        return unitRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private void validateUniqueUnitName(String unitName) {
        if (unitRepository.existsByUnitNameIgnoreCase(unitName)) {
            throw new DuplicateResourceException(RESOURCE, "unitName", unitName);
        }
    }

    private void validateUniqueCode(String code) {
        if (unitRepository.existsByCodeIgnoreCase(code)) {
            throw new DuplicateResourceException(RESOURCE, "code", code);
        }
    }

    // " kg " -> "KG"
    private static String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }

    // bulk: the single create / update / delete, row by row, in one transaction - all rows or none

    @Transactional
    public List<UnitMasterResponse> createAll(List<UnitMasterCreateRequest> rows) {
        // nothing unique may repeat inside the request; checked before anything is saved
        Bulk.requireNoRepeats(rows, Bulk.field("unitName", UnitMasterCreateRequest::unitName), Bulk.field("code", UnitMasterCreateRequest::code));
        List<UnitMasterResponse> saved = Bulk.create(rows, this::create);
        log.info("Unit bulk created: count={}", saved.size());
        return saved;
    }

    @Transactional
    public List<UnitMasterResponse> updateAll(List<BulkUpdateItem<UnitMasterUpdateRequest>> rows) {
        Bulk.requireNoRepeatsInUpdates(rows, Bulk.field("unitName", UnitMasterUpdateRequest::unitName), Bulk.field("code", UnitMasterUpdateRequest::code));
        List<UnitMasterResponse> saved = Bulk.update(rows, this::updateByUid);
        log.info("Unit bulk updated: count={}", saved.size());
        return saved;
    }

    @Transactional
    public int deleteAll(List<String> uids) {
        int deleted = Bulk.delete(uids, this::deleteByUid);
        log.info("Unit bulk deleted: count={}", deleted);
        return deleted;
    }
}
