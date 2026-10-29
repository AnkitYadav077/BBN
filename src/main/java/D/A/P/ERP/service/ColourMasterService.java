package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.ColourMasterMapper;
import D.A.P.ERP.payload.request.ColourMasterRequest;
import D.A.P.ERP.payload.response.ColourMasterResponse;
import D.A.P.ERP.repo.MiscellaneousMasterRepository;
import D.A.P.ERP.repo.SKUMasterRepository;
import D.A.P.ERP.repo.SubItemMasterRepository;
import D.A.P.ERP.repo.YarnMasterRepository;
import D.A.P.ERP.repo.ColourMasterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ColourMasterService extends BaseService {

    private static final String RESOURCE = "Colour";

    private final ColourMasterRepository colourMasterRepository;
    private final SKUMasterRepository skuMasterRepository;
    private final MiscellaneousMasterRepository miscellaneousMasterRepository;
    private final YarnMasterRepository yarnMasterRepository;
    private final SubItemMasterRepository subItemMasterRepository;
    private final ColourMasterMapper colourMasterMapper;
    private final AuditService auditService;

    @Transactional
    public ColourMasterResponse create(ColourMasterRequest request) {
        String name = normalize(request.colourName());
        validateUniqueName(name);

        ColourMaster entity = new ColourMaster();
        entity.setColourName(name);

        ColourMaster saved = colourMasterRepository.save(entity);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getColourName());
        log.info("Colour created: uid={}, colourName={}", saved.getUid(), saved.getColourName());

        return colourMasterMapper.toResponse(saved);
    }

    public ColourMasterResponse getByUid(String uid) {
        ColourMaster entity = findByUid(uid);
        log.info("Colour fetched: uid={}", uid);

        return colourMasterMapper.toResponse(entity);
    }

    public List<ColourMasterResponse> getAll() {
        List<ColourMaster> all = colourMasterRepository.findAll();
        log.info("All colours fetched: count={}", all.size());

        return colourMasterMapper.toResponseList(all);
    }

    @Transactional
    public ColourMasterResponse updateByUid(String uid, ColourMasterRequest request) {
        ColourMaster entity = findByUid(uid);

        String oldName = entity.getColourName();
        String newName = normalize(request.colourName());
        if (newName.equals(oldName)) {
            return colourMasterMapper.toResponse(entity);
        }
        // a rename that only changes case still belongs to this row, so it is not a duplicate
        if (!newName.equalsIgnoreCase(oldName)) {
            validateUniqueName(newName);
        }

        entity.setColourName(newName);
        auditService.recordUpdate(RESOURCE, uid, newName, List.of(new AuditChange("colourName", oldName, newName)));

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        ColourMaster updated = colourMasterRepository.saveAndFlush(entity);
        log.info("Colour updated: uid={}, colourName {} -> {}", uid, oldName, newName);

        return colourMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        ColourMaster entity = findByUid(uid);
        if (skuMasterRepository.existsByColour(entity)) {
            throw new BadRequestException("Cannot delete colour " + entity.getColourName() + " because SKUs use it");
        }
        if (subItemMasterRepository.existsByColour(entity)) {
            throw new BadRequestException("Cannot delete colour " + entity.getColourName()
                    + " because sub items use it");
        }
        if (yarnMasterRepository.existsByColour(entity)) {
            throw new BadRequestException("Cannot delete colour " + entity.getColourName()
                    + " because yarns use it");
        }
        if (miscellaneousMasterRepository.existsByColour(entity)) {
            throw new BadRequestException("Cannot delete colour " + entity.getColourName()
                    + " because miscellaneous items use it");
        }

        auditService.recordDelete(RESOURCE, uid, entity.getColourName());
        colourMasterRepository.delete(entity);
        log.info("Colour deleted: uid={}, colourName={}", uid, entity.getColourName());
    }

    private ColourMaster findByUid(String uid) {
        return colourMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private void validateUniqueName(String name) {
        if (colourMasterRepository.existsByColourNameIgnoreCase(name)) {
            throw new DuplicateResourceException(RESOURCE, "colourName", name);
        }
    }

    // "  hand   loom " -> "hand loom"
    private static String normalize(String name) {
        return name.trim().replaceAll("\s+", " ");
    }
}
