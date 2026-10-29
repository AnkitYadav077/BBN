package D.A.P.ERP.service;

import D.A.P.ERP.entity.AccessoriesMaster;
import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.QualityMaster;
import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.entity.core.BaseEntity;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.AccessoriesMasterMapper;
import D.A.P.ERP.payload.request.AccessoriesMasterCreateRequest;
import D.A.P.ERP.payload.request.AccessoriesMasterUpdateRequest;
import D.A.P.ERP.payload.response.AccessoriesMasterResponse;
import D.A.P.ERP.repo.BomRepository;
import D.A.P.ERP.repo.AccessoriesMasterRepository;
import D.A.P.ERP.repo.QualityMasterRepository;
import D.A.P.ERP.repo.SizeMasterRepository;
import D.A.P.ERP.repo.UnitMasterRepository;
import D.A.P.ERP.utils.ChangeTracker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccessoriesMasterService extends BaseService {

    private static final String RESOURCE = "Accessory";

    private final AccessoriesMasterRepository accessoriesMasterRepository;
    private final SizeMasterRepository sizeMasterRepository;
    private final QualityMasterRepository qualityMasterRepository;
    private final UnitMasterRepository unitMasterRepository;
    private final AccessoriesMasterMapper accessoriesMasterMapper;
    private final BomRepository bomRepository;
    private final AuditService auditService;

    @Transactional
    public AccessoriesMasterResponse create(AccessoriesMasterCreateRequest request) {
        String accessoriesName = normalize(request.accessoriesName());

        SizeMaster size = findSize(request.sizeUid());
        QualityMaster quality = request.qualityUid() == null ? null : findQuality(request.qualityUid());
        UnitMaster unit = request.unitUid() == null ? null : findUnit(request.unitUid());

        validateUnique(accessoriesName, size, quality, unit, null);

        AccessoriesMaster entity = new AccessoriesMaster();
        entity.setAccessoriesName(accessoriesName);
        entity.setSize(size);
        entity.setQuality(quality);
        entity.setUnit(unit);
        // a row is active unless it is explicitly created switched off
        entity.setStatus(!Boolean.FALSE.equals(request.status()));

        AccessoriesMaster saved = accessoriesMasterRepository.save(entity);
        auditService.recordCreate(RESOURCE, saved.getUid(), describe(saved));
        log.info("Accessory created: uid={}, accessoriesName={}, size={}, quality={}, unit={}, status={}", saved.getUid(),
                saved.getAccessoriesName(),
                saved.getSize().getSizeName(),
                label(saved.getQuality(), QualityMaster::getQualityName),
                label(saved.getUnit(), UnitMaster::getUnitName),
                saved.isStatus());

        return accessoriesMasterMapper.toResponse(saved);
    }

    public AccessoriesMasterResponse getByUid(String uid) {
        AccessoriesMaster entity = findByUid(uid);
        log.info("Accessory fetched: uid={}", uid);

        return accessoriesMasterMapper.toResponse(entity);
    }

    public List<AccessoriesMasterResponse> getAll() {
        List<AccessoriesMaster> all = accessoriesMasterRepository.findAll();
        log.info("All accessories fetched: count={}", all.size());

        return accessoriesMasterMapper.toResponseList(all);
    }

    @Transactional
    public AccessoriesMasterResponse updateByUid(String uid, AccessoriesMasterUpdateRequest request) {
        AccessoriesMaster entity = findByUid(uid);

        // what the row will look like afterwards: whatever was sent, otherwise what is there
        String accessoriesName = request.accessoriesName() == null
                ? entity.getAccessoriesName()
                : normalize(request.accessoriesName());

        SizeMaster size = request.sizeUid() == null
                ? entity.getSize()
                : findSize(request.sizeUid());
        QualityMaster quality = request.qualityUid() == null
                ? entity.getQuality()
                : findQuality(request.qualityUid());
        UnitMaster unit = request.unitUid() == null
                ? entity.getUnit()
                : findUnit(request.unitUid());


        List<AuditChange> changes = new ArrayList<>();
        track("accessoriesName", entity.getAccessoriesName(), accessoriesName, changes);
        trackLink("size", entity.getSize(), size, SizeMaster::getSizeName, changes);
        trackLink("quality", entity.getQuality(), quality, QualityMaster::getQualityName, changes);
        trackLink("unit", entity.getUnit(), unit, UnitMaster::getUnitName, changes);
        if (request.status() != null && request.status() != entity.isStatus()) {
            changes.add(new AuditChange("status", entity.isStatus(), request.status()));
        }
        if (changes.isEmpty()) {
            return accessoriesMasterMapper.toResponse(entity);
        }
        validateUnique(accessoriesName, size, quality, unit, uid);

        entity.setAccessoriesName(accessoriesName);
        entity.setSize(size);
        entity.setQuality(quality);
        entity.setUnit(unit);
        if (request.status() != null) {
            entity.setStatus(request.status());
        }
        auditService.recordUpdate(RESOURCE, uid, describe(entity), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        AccessoriesMaster updated = accessoriesMasterRepository.saveAndFlush(entity);
        log.info("Accessory updated: uid={}, changedFields={}", uid, ChangeTracker.fieldNames(changes));

        return accessoriesMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        AccessoriesMaster entity = findByUid(uid);

        if (bomRepository.isAccessoryUsed(entity)) {
            throw new BadRequestException("Cannot delete accessory " + entity.getAccessoriesName()
                    + " because BOMs use it");
        }

        auditService.recordDelete(RESOURCE, uid, describe(entity));
        accessoriesMasterRepository.delete(entity);
        log.info("Accessory deleted: uid={}, accessoriesName={}", uid, entity.getAccessoriesName());
    }

    private AccessoriesMaster findByUid(String uid) {
        return accessoriesMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private SizeMaster findSize(String uid) {
        return sizeMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Size", "uid", uid));
    }

    private QualityMaster findQuality(String uid) {
        return qualityMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Quality", "uid", uid));
    }

    private UnitMaster findUnit(String uid) {
        return unitMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Unit", "uid", uid));
    }

    /**
     * The name alone can repeat, so the clash is looked for on the whole combination - and the
     * error names the whole combination too, otherwise it reads as though the name alone were
     * taken and whoever hit it would keep retrying with the same other fields.
     */
    private void validateUnique(String accessoriesName,
                                SizeMaster size,
                                QualityMaster quality,
                                UnitMaster unit,
                                String excludeUid) {
        if (accessoriesMasterRepository.existsDuplicate(accessoriesName, size, quality, unit, excludeUid)) {
            throw new DuplicateResourceException(RESOURCE, "accessoriesName + size + quality + unit", accessoriesName
                    + " / " + size.getSizeName()
                    + " / " + label(quality, QualityMaster::getQualityName)
                    + " / " + label(unit, UnitMaster::getUnitName));
        }
    }

    private static void track(String field, String oldValue, String newValue, List<AuditChange> changes) {
        if (!Objects.equals(oldValue, newValue)) {
            changes.add(new AuditChange(field, oldValue, newValue));
        }
    }

    /**
     * Records a swapped master under the readable name of each side rather than its uid. Either
     * side may be null, because some links are optional.
     */
    private static <T extends BaseEntity> void trackLink(
            String field, T current, T replacement, Function<T, String> nameOf, List<AuditChange> changes) {
        String currentUid = current == null ? null : current.getUid();
        String replacementUid = replacement == null ? null : replacement.getUid();
        if (!Objects.equals(currentUid, replacementUid)) {
            changes.add(new AuditChange(field, label(current, nameOf), label(replacement, nameOf)));
        }
    }

    // a link that is not set reads as "-" rather than disappearing from the label
    private static <T> String label(T link, Function<T, String> name) {
        return link == null ? "-" : name.apply(link);
    }

    // what an audit entry is filed under, e.g. "Zip / 6 inch / A grade / PCS"
    private static String describe(AccessoriesMaster entity) {
        return entity.getAccessoriesName()
                + " / " + entity.getSize().getSizeName()
                + " / " + label(entity.getQuality(), QualityMaster::getQualityName)
                + " / " + label(entity.getUnit(), UnitMaster::getUnitName);
    }

    // "  hand   loom " -> "hand loom"
    private static String normalize(String name) {
        return name.trim().replaceAll("\\s+", " ");
    }
}
