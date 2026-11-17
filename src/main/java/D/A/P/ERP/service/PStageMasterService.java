package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.PStageMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.PStageMasterMapper;
import D.A.P.ERP.payload.request.PStageMasterRequest;
import D.A.P.ERP.payload.response.PStageMasterResponse;
import D.A.P.ERP.repo.PStageMasterRepository;
import D.A.P.ERP.repo.ProductionOrderRepository;
import D.A.P.ERP.repo.SkuPstageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PStageMasterService extends BaseService {

    private static final String RESOURCE = "Production stage";

    private final PStageMasterRepository pstageMasterRepository;
    private final SkuPstageRepository skuPstageRepository;
    private final ProductionOrderRepository productionOrderRepository;
    private final PStageMasterMapper pstageMasterMapper;
    private final AuditService auditService;

    @Transactional
    public PStageMasterResponse create(PStageMasterRequest request) {
        String name = normalize(request.pstageName());
        validateUniqueName(name);

        PStageMaster pstage = new PStageMaster();
        pstage.setPstageName(name);

        PStageMaster saved = pstageMasterRepository.save(pstage);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getPstageName());
        log.info("Production stage created: uid={}, pstageName={}", saved.getUid(), saved.getPstageName());

        return pstageMasterMapper.toResponse(saved);
    }

    public PStageMasterResponse getByUid(String uid) {
        PStageMaster pstage = findByUid(uid);
        log.info("Production stage fetched: uid={}", uid);

        return pstageMasterMapper.toResponse(pstage);
    }

    public List<PStageMasterResponse> getAll() {
        List<PStageMaster> all = pstageMasterRepository.findAll();
        log.info("All production stages fetched: count={}", all.size());

        return pstageMasterMapper.toResponseList(all);
    }

    @Transactional
    public PStageMasterResponse updateByUid(String uid, PStageMasterRequest request) {
        PStageMaster pstage = findByUid(uid);

        String oldName = pstage.getPstageName();
        String newName = normalize(request.pstageName());
        if (newName.equals(oldName)) {
            return pstageMasterMapper.toResponse(pstage);
        }
        // a rename that only changes case still belongs to this row, so it is not a duplicate
        if (!newName.equalsIgnoreCase(oldName)) {
            validateUniqueName(newName);
        }

        pstage.setPstageName(newName);
        auditService.recordUpdate(RESOURCE, uid, newName, List.of(new AuditChange("pstageName", oldName, newName)));

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        PStageMaster updated = pstageMasterRepository.saveAndFlush(pstage);
        log.info("Production stage updated: uid={}, pstageName {} -> {}", uid, oldName, newName);

        return pstageMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        PStageMaster pstage = findByUid(uid);
        if (skuPstageRepository.existsByPstage(pstage)) {
            throw new BadRequestException("Cannot delete production stage " + pstage.getPstageName()
                    + " because SKUs use it");
        }
        if (productionOrderRepository.existsByPstage(pstage)) {
            throw new BadRequestException("Cannot delete production stage " + pstage.getPstageName()
                    + " because production orders have been cut for it");
        }

        auditService.recordDelete(RESOURCE, uid, pstage.getPstageName());
        pstageMasterRepository.delete(pstage);
        log.info("Production stage deleted: uid={}, pstageName={}", uid, pstage.getPstageName());
    }

    private PStageMaster findByUid(String uid) {
        return pstageMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private void validateUniqueName(String name) {
        if (pstageMasterRepository.existsByPstageNameIgnoreCase(name)) {
            throw new DuplicateResourceException(RESOURCE, "pstageName", name);
        }
    }

    // "  fabric   weaving " -> "fabric weaving"
    private static String normalize(String name) {
        return name.trim().replaceAll("\s+", " ");
    }
}
