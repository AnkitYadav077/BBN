package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.ShapeMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.ShapeMasterMapper;
import D.A.P.ERP.payload.request.ShapeMasterRequest;
import D.A.P.ERP.payload.response.ShapeMasterResponse;
import D.A.P.ERP.repo.SKUMasterRepository;
import D.A.P.ERP.repo.ShapeMasterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ShapeMasterService extends BaseService {

    private static final String RESOURCE = "Shape";

    private final ShapeMasterRepository shapeMasterRepository;
    private final SKUMasterRepository skuMasterRepository;
    private final ShapeMasterMapper shapeMasterMapper;
    private final AuditService auditService;

    @Transactional
    public ShapeMasterResponse create(ShapeMasterRequest request) {
        String name = normalize(request.shapeName());
        validateUniqueName(name);

        ShapeMaster entity = new ShapeMaster();
        entity.setShapeName(name);

        ShapeMaster saved = shapeMasterRepository.save(entity);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getShapeName());
        log.info("Shape created: uid={}, shapeName={}", saved.getUid(), saved.getShapeName());

        return shapeMasterMapper.toResponse(saved);
    }

    public ShapeMasterResponse getByUid(String uid) {
        ShapeMaster entity = findByUid(uid);
        log.info("Shape fetched: uid={}", uid);

        return shapeMasterMapper.toResponse(entity);
    }

    public List<ShapeMasterResponse> getAll() {
        List<ShapeMaster> all = shapeMasterRepository.findAll();
        log.info("All shapes fetched: count={}", all.size());

        return shapeMasterMapper.toResponseList(all);
    }

    @Transactional
    public ShapeMasterResponse updateByUid(String uid, ShapeMasterRequest request) {
        ShapeMaster entity = findByUid(uid);

        String oldName = entity.getShapeName();
        String newName = normalize(request.shapeName());
        if (newName.equals(oldName)) {
            return shapeMasterMapper.toResponse(entity);
        }
        // a rename that only changes case still belongs to this row, so it is not a duplicate
        if (!newName.equalsIgnoreCase(oldName)) {
            validateUniqueName(newName);
        }

        entity.setShapeName(newName);
        auditService.recordUpdate(RESOURCE, uid, newName, List.of(new AuditChange("shapeName", oldName, newName)));

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        ShapeMaster updated = shapeMasterRepository.saveAndFlush(entity);
        log.info("Shape updated: uid={}, shapeName {} -> {}", uid, oldName, newName);

        return shapeMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        ShapeMaster entity = findByUid(uid);
        if (skuMasterRepository.existsByShape(entity)) {
            throw new BadRequestException("Cannot delete shape " + entity.getShapeName() + " because SKUs use it");
        }

        auditService.recordDelete(RESOURCE, uid, entity.getShapeName());
        shapeMasterRepository.delete(entity);
        log.info("Shape deleted: uid={}, shapeName={}", uid, entity.getShapeName());
    }

    private ShapeMaster findByUid(String uid) {
        return shapeMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private void validateUniqueName(String name) {
        if (shapeMasterRepository.existsByShapeNameIgnoreCase(name)) {
            throw new DuplicateResourceException(RESOURCE, "shapeName", name);
        }
    }

    // "  hand   loom " -> "hand loom"
    private static String normalize(String name) {
        return name.trim().replaceAll("\s+", " ");
    }
}
