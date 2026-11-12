package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.MaterialTypeMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.MaterialTypeMasterMapper;
import D.A.P.ERP.payload.request.MaterialTypeMasterRequest;
import D.A.P.ERP.payload.response.MaterialTypeMasterResponse;
import D.A.P.ERP.repo.MaterialTypeMasterRepository;
import D.A.P.ERP.repo.SubItemMasterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * What kind of material a sub item is. One field, kept as a master so the list can be added to
 * without a release.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MaterialTypeMasterService extends BaseService {

    private static final String RESOURCE = "Material type";

    private final MaterialTypeMasterRepository materialTypeMasterRepository;
    private final SubItemMasterRepository subItemMasterRepository;
    private final MaterialTypeMasterMapper materialTypeMasterMapper;
    private final AuditService auditService;

    @Transactional
    public MaterialTypeMasterResponse create(MaterialTypeMasterRequest request) {
        String name = normalize(request.materialTypeName());
        validateUniqueName(name);

        MaterialTypeMaster entity = new MaterialTypeMaster();
        entity.setMaterialTypeName(name);

        MaterialTypeMaster saved = materialTypeMasterRepository.save(entity);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getMaterialTypeName());
        log.info("Material type created: uid={}, materialTypeName={}", saved.getUid(),
                saved.getMaterialTypeName());

        return materialTypeMasterMapper.toResponse(saved);
    }

    public MaterialTypeMasterResponse getByUid(String uid) {
        MaterialTypeMaster entity = findByUid(uid);
        log.info("Material type fetched: uid={}", uid);

        return materialTypeMasterMapper.toResponse(entity);
    }

    public List<MaterialTypeMasterResponse> getAll() {
        List<MaterialTypeMaster> all = materialTypeMasterRepository.findAll();
        log.info("All material types fetched: count={}", all.size());

        return materialTypeMasterMapper.toResponseList(all);
    }

    @Transactional
    public MaterialTypeMasterResponse updateByUid(String uid, MaterialTypeMasterRequest request) {
        MaterialTypeMaster entity = findByUid(uid);
        String oldName = entity.getMaterialTypeName();
        String newName = normalize(request.materialTypeName());
        if (newName.equals(oldName)) {
            return materialTypeMasterMapper.toResponse(entity);
        }
        // a rename that only changes case still belongs to this row, so it is not a duplicate
        if (!newName.equalsIgnoreCase(oldName)) {
            validateUniqueName(newName);
        }
        entity.setMaterialTypeName(newName);

        auditService.recordUpdate(RESOURCE, uid, newName,
                List.of(new AuditChange("materialTypeName", oldName, newName)));
        // flush so @PreUpdate sets lastModifiedDate before the response is built
        MaterialTypeMaster updated = materialTypeMasterRepository.saveAndFlush(entity);
        log.info("Material type updated: uid={}, materialTypeName {} -> {}", uid, oldName, newName);

        return materialTypeMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        MaterialTypeMaster entity = findByUid(uid);

        if (subItemMasterRepository.existsByMaterialType(entity)) {
            throw new BadRequestException("Cannot delete material type "
                    + entity.getMaterialTypeName() + " because sub items use it");
        }

        auditService.recordDelete(RESOURCE, uid, entity.getMaterialTypeName());
        materialTypeMasterRepository.delete(entity);
        log.info("Material type deleted: uid={}, materialTypeName={}", uid,
                entity.getMaterialTypeName());
    }

    private MaterialTypeMaster findByUid(String uid) {
        return materialTypeMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private void validateUniqueName(String name) {
        if (materialTypeMasterRepository.existsByMaterialTypeNameIgnoreCase(name)) {
            throw new DuplicateResourceException(RESOURCE, "materialTypeName", name);
        }
    }

    // "  hand   tufted " -> "hand tufted"
    private static String normalize(String name) {
        return name.trim().replaceAll("\s+", " ");
    }
}
