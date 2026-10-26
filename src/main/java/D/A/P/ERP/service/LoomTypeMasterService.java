package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.LoomTypeMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.LoomTypeMasterMapper;
import D.A.P.ERP.payload.request.LoomTypeMasterRequest;
import D.A.P.ERP.payload.response.LoomTypeMasterResponse;
import D.A.P.ERP.repo.SKUMasterRepository;
import D.A.P.ERP.repo.LoomTypeMasterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LoomTypeMasterService extends BaseService {

    private static final String RESOURCE = "Loom type";

    private final LoomTypeMasterRepository loomTypeMasterRepository;
    private final SKUMasterRepository skuMasterRepository;
    private final LoomTypeMasterMapper loomTypeMasterMapper;
    private final AuditService auditService;

    @Transactional
    public LoomTypeMasterResponse create(LoomTypeMasterRequest request) {
        String name = normalize(request.loomTypeName());
        validateUniqueName(name);

        LoomTypeMaster entity = new LoomTypeMaster();
        entity.setLoomTypeName(name);

        LoomTypeMaster saved = loomTypeMasterRepository.save(entity);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getLoomTypeName());
        log.info("Loom type created: uid={}, loomTypeName={}", saved.getUid(), saved.getLoomTypeName());

        return loomTypeMasterMapper.toResponse(saved);
    }

    public LoomTypeMasterResponse getByUid(String uid) {
        LoomTypeMaster entity = findByUid(uid);
        log.info("Loom type fetched: uid={}", uid);

        return loomTypeMasterMapper.toResponse(entity);
    }

    public List<LoomTypeMasterResponse> getAll() {
        List<LoomTypeMaster> all = loomTypeMasterRepository.findAll();
        log.info("All loom types fetched: count={}", all.size());

        return loomTypeMasterMapper.toResponseList(all);
    }

    @Transactional
    public LoomTypeMasterResponse updateByUid(String uid, LoomTypeMasterRequest request) {
        LoomTypeMaster entity = findByUid(uid);

        String oldName = entity.getLoomTypeName();
        String newName = normalize(request.loomTypeName());
        if (newName.equals(oldName)) {
            return loomTypeMasterMapper.toResponse(entity);
        }
        // a rename that only changes case still belongs to this row, so it is not a duplicate
        if (!newName.equalsIgnoreCase(oldName)) {
            validateUniqueName(newName);
        }

        entity.setLoomTypeName(newName);
        auditService.recordUpdate(RESOURCE, uid, newName, List.of(new AuditChange("loomTypeName", oldName, newName)));

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        LoomTypeMaster updated = loomTypeMasterRepository.saveAndFlush(entity);
        log.info("Loom type updated: uid={}, loomTypeName {} -> {}", uid, oldName, newName);

        return loomTypeMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        LoomTypeMaster entity = findByUid(uid);
        if (skuMasterRepository.existsByLoomType(entity)) {
            throw new BadRequestException("Cannot delete loom type " + entity.getLoomTypeName() + " because SKUs use it");
        }

        auditService.recordDelete(RESOURCE, uid, entity.getLoomTypeName());
        loomTypeMasterRepository.delete(entity);
        log.info("Loom type deleted: uid={}, loomTypeName={}", uid, entity.getLoomTypeName());
    }

    private LoomTypeMaster findByUid(String uid) {
        return loomTypeMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private void validateUniqueName(String name) {
        if (loomTypeMasterRepository.existsByLoomTypeNameIgnoreCase(name)) {
            throw new DuplicateResourceException(RESOURCE, "loomTypeName", name);
        }
    }

    // "  hand   loom " -> "hand loom"
    private static String normalize(String name) {
        return name.trim().replaceAll("\s+", " ");
    }
}
