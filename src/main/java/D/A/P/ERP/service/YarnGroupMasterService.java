package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.YarnGroupMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.YarnGroupMasterMapper;
import D.A.P.ERP.payload.request.YarnGroupMasterRequest;
import D.A.P.ERP.payload.response.YarnGroupMasterResponse;
import D.A.P.ERP.repo.YarnMasterRepository;
import D.A.P.ERP.repo.YarnGroupMasterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class YarnGroupMasterService extends BaseService {

    private static final String RESOURCE = "Yarn group";

    private final YarnGroupMasterRepository yarnGroupMasterRepository;
    private final YarnMasterRepository yarnMasterRepository;
    private final YarnGroupMasterMapper yarnGroupMasterMapper;
    private final AuditService auditService;

    @Transactional
    public YarnGroupMasterResponse create(YarnGroupMasterRequest request) {
        String name = normalize(request.groupName());
        validateUniqueName(name);

        YarnGroupMaster entity = new YarnGroupMaster();
        entity.setGroupName(name);

        YarnGroupMaster saved = yarnGroupMasterRepository.save(entity);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getGroupName());
        log.info("Yarn group created: uid={}, groupName={}", saved.getUid(), saved.getGroupName());

        return yarnGroupMasterMapper.toResponse(saved);
    }

    public YarnGroupMasterResponse getByUid(String uid) {
        YarnGroupMaster entity = findByUid(uid);
        log.info("Yarn group fetched: uid={}", uid);

        return yarnGroupMasterMapper.toResponse(entity);
    }

    public List<YarnGroupMasterResponse> getAll() {
        List<YarnGroupMaster> all = yarnGroupMasterRepository.findAll();
        log.info("All yarn groups fetched: count={}", all.size());

        return yarnGroupMasterMapper.toResponseList(all);
    }

    @Transactional
    public YarnGroupMasterResponse updateByUid(String uid, YarnGroupMasterRequest request) {
        YarnGroupMaster entity = findByUid(uid);

        String oldName = entity.getGroupName();
        String newName = normalize(request.groupName());
        if (newName.equals(oldName)) {
            return yarnGroupMasterMapper.toResponse(entity);
        }
        // a rename that only changes case still belongs to this row, so it is not a duplicate
        if (!newName.equalsIgnoreCase(oldName)) {
            validateUniqueName(newName);
        }

        entity.setGroupName(newName);
        auditService.recordUpdate(RESOURCE, uid, newName, List.of(new AuditChange("groupName", oldName, newName)));

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        YarnGroupMaster updated = yarnGroupMasterRepository.saveAndFlush(entity);
        log.info("Yarn group updated: uid={}, groupName {} -> {}", uid, oldName, newName);

        return yarnGroupMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        YarnGroupMaster entity = findByUid(uid);
        if (yarnMasterRepository.existsByYarnGroup(entity)) {
            throw new BadRequestException("Cannot delete yarn group " + entity.getGroupName()
                    + " because yarns use it");
        }

        auditService.recordDelete(RESOURCE, uid, entity.getGroupName());
        yarnGroupMasterRepository.delete(entity);
        log.info("Yarn group deleted: uid={}, groupName={}", uid, entity.getGroupName());
    }

    private YarnGroupMaster findByUid(String uid) {
        return yarnGroupMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private void validateUniqueName(String name) {
        if (yarnGroupMasterRepository.existsByGroupNameIgnoreCase(name)) {
            throw new DuplicateResourceException(RESOURCE, "groupName", name);
        }
    }

    // "  hand   loom " -> "hand loom"
    private static String normalize(String name) {
        return name.trim().replaceAll("\\s+", " ");
    }
}
