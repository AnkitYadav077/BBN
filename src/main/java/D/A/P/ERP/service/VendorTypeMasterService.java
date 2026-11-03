package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.VendorTypeMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.VendorTypeMasterMapper;
import D.A.P.ERP.payload.request.VendorTypeMasterRequest;
import D.A.P.ERP.payload.response.VendorTypeMasterResponse;
import D.A.P.ERP.repo.VendorMasterRepository;
import D.A.P.ERP.repo.VendorTypeMasterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * What kind of thing a vendor supplies. One field, kept as a master so the list can be added to
 * without a release.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VendorTypeMasterService extends BaseService {

    private static final String RESOURCE = "Vendor type";

    private final VendorTypeMasterRepository vendorTypeMasterRepository;
    private final VendorMasterRepository vendorMasterRepository;
    private final VendorTypeMasterMapper vendorTypeMasterMapper;
    private final AuditService auditService;

    @Transactional
    public VendorTypeMasterResponse create(VendorTypeMasterRequest request) {
        String name = normalize(request.vendorTypeName());
        validateUniqueName(name);

        VendorTypeMaster entity = new VendorTypeMaster();
        entity.setVendorTypeName(name);

        VendorTypeMaster saved = vendorTypeMasterRepository.save(entity);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getVendorTypeName());
        log.info("Vendor type created: uid={}, vendorTypeName={}", saved.getUid(), saved.getVendorTypeName());

        return vendorTypeMasterMapper.toResponse(saved);
    }

    public VendorTypeMasterResponse getByUid(String uid) {
        VendorTypeMaster entity = findByUid(uid);
        log.info("Vendor type fetched: uid={}", uid);

        return vendorTypeMasterMapper.toResponse(entity);
    }

    public List<VendorTypeMasterResponse> getAll() {
        List<VendorTypeMaster> all = vendorTypeMasterRepository.findAll();
        log.info("All vendor types fetched: count={}", all.size());

        return vendorTypeMasterMapper.toResponseList(all);
    }

    @Transactional
    public VendorTypeMasterResponse updateByUid(String uid, VendorTypeMasterRequest request) {
        VendorTypeMaster entity = findByUid(uid);
        String oldName = entity.getVendorTypeName();
        String newName = normalize(request.vendorTypeName());
        if (newName.equals(oldName)) {
            return vendorTypeMasterMapper.toResponse(entity);
        }
        // a rename that only changes case still belongs to this row, so it is not a duplicate
        if (!newName.equalsIgnoreCase(oldName)) {
            validateUniqueName(newName);
        }
        entity.setVendorTypeName(newName);

        auditService.recordUpdate(RESOURCE, uid, newName,
                List.of(new AuditChange("vendorTypeName", oldName, newName)));
        // flush so @PreUpdate sets lastModifiedDate before the response is built
        VendorTypeMaster updated = vendorTypeMasterRepository.saveAndFlush(entity);
        log.info("Vendor type updated: uid={}, vendorTypeName {} -> {}", uid, oldName, newName);

        return vendorTypeMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        VendorTypeMaster entity = findByUid(uid);

        if (vendorMasterRepository.existsByVendorType(entity)) {
            throw new BadRequestException("Cannot delete vendor type " + entity.getVendorTypeName()
                    + " because vendors use it");
        }

        auditService.recordDelete(RESOURCE, uid, entity.getVendorTypeName());
        vendorTypeMasterRepository.delete(entity);
        log.info("Vendor type deleted: uid={}, vendorTypeName={}", uid, entity.getVendorTypeName());
    }

    private VendorTypeMaster findByUid(String uid) {
        return vendorTypeMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private void validateUniqueName(String name) {
        if (vendorTypeMasterRepository.existsByVendorTypeNameIgnoreCase(name)) {
            throw new DuplicateResourceException(RESOURCE, "vendorTypeName", name);
        }
    }

    // "  raw   material " -> "raw material"
    private static String normalize(String name) {
        return name.trim().replaceAll("\s+", " ");
    }
}
