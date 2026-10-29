package D.A.P.ERP.service;

import D.A.P.ERP.entity.AccessoriesMaster;
import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.entity.core.BaseEntity;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.AccessoriesMasterMapper;
import D.A.P.ERP.payload.request.AccessoriesMasterCreateRequest;
import D.A.P.ERP.payload.request.AccessoriesMasterUpdateRequest;
import D.A.P.ERP.payload.response.AccessoriesMasterResponse;
import D.A.P.ERP.repo.AccessoriesMasterRepository;
import D.A.P.ERP.repo.SizeMasterRepository;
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
    private final AccessoriesMasterMapper accessoriesMasterMapper;
    private final AuditService auditService;

    @Transactional
    public AccessoriesMasterResponse create(AccessoriesMasterCreateRequest request) {
        String accessoriesName = normalize(request.accessoriesName());
        SizeMaster size = findSize(request.sizeUid());
        String quality = normalize(request.quality());
        validateUnique(accessoriesName, size, quality, null);

        AccessoriesMaster entity = new AccessoriesMaster();
        entity.setAccessoriesName(accessoriesName);
        entity.setSize(size);
        entity.setQuality(quality);

        AccessoriesMaster saved = accessoriesMasterRepository.save(entity);
        auditService.recordCreate(RESOURCE, saved.getUid(), describe(saved));
        log.info("Accessory created: uid={}, accessoriesName={}, size={}, quality={}", saved.getUid(),
                saved.getAccessoriesName(),
                saved.getSize().getSizeName(),
                saved.getQuality());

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
        String quality = request.quality() == null
                ? entity.getQuality()
                : normalize(request.quality());

        List<AuditChange> changes = new ArrayList<>();
        track("accessoriesName", entity.getAccessoriesName(), accessoriesName, changes);
        trackLink("size", entity.getSize(), size, SizeMaster::getSizeName, changes);
        track("quality", entity.getQuality(), quality, changes);
        if (changes.isEmpty()) {
            return accessoriesMasterMapper.toResponse(entity);
        }
        validateUnique(accessoriesName, size, quality, uid);

        entity.setAccessoriesName(accessoriesName);
        entity.setSize(size);
        entity.setQuality(quality);
        auditService.recordUpdate(RESOURCE, uid, describe(entity), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        AccessoriesMaster updated = accessoriesMasterRepository.saveAndFlush(entity);
        log.info("Accessory updated: uid={}, changedFields={}", uid, ChangeTracker.fieldNames(changes));

        return accessoriesMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        AccessoriesMaster entity = findByUid(uid);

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

    /**
     * The name alone can repeat, so the clash is looked for on the whole combination - and the
     * error names the whole combination too, otherwise it reads as though the name alone were
     * taken and whoever hit it would keep retrying with the same other fields.
     */
    private void validateUnique(String accessoriesName,
                                SizeMaster size,
                                String quality,
                                String excludeUid) {
        if (accessoriesMasterRepository.existsDuplicate(accessoriesName, size, quality, excludeUid)) {
            throw new DuplicateResourceException(RESOURCE, "accessoriesName + size + quality", accessoriesName
                    + " / " + size.getSizeName()
                    + " / " + quality);
        }
    }

    private static void track(String field, String oldValue, String newValue, List<AuditChange> changes) {
        if (!newValue.equals(oldValue)) {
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

    // what an audit entry is filed under, e.g. "Zip / 6 inch / A grade"
    private static String describe(AccessoriesMaster entity) {
        return entity.getAccessoriesName()
                + " / " + entity.getSize().getSizeName()
                + " / " + entity.getQuality();
    }

    // "  hand   loom " -> "hand loom"
    private static String normalize(String name) {
        return name.trim().replaceAll("\\s+", " ");
    }
}
