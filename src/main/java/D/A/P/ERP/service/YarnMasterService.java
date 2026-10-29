package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.YarnMaster;
import D.A.P.ERP.entity.core.BaseEntity;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.YarnMasterMapper;
import D.A.P.ERP.payload.request.YarnMasterCreateRequest;
import D.A.P.ERP.payload.request.YarnMasterUpdateRequest;
import D.A.P.ERP.payload.response.YarnMasterResponse;
import D.A.P.ERP.repo.ColourMasterRepository;
import D.A.P.ERP.repo.YarnMasterRepository;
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
public class YarnMasterService extends BaseService {

    private static final String RESOURCE = "Yarn";

    private final YarnMasterRepository yarnMasterRepository;
    private final ColourMasterRepository colourMasterRepository;
    private final YarnMasterMapper yarnMasterMapper;
    private final AuditService auditService;

    @Transactional
    public YarnMasterResponse create(YarnMasterCreateRequest request) {
        String yarnName = normalize(request.yarnName());
        ColourMaster colour = findColour(request.colourUid());

        validateUnique(yarnName, colour, null);

        YarnMaster entity = new YarnMaster();
        entity.setYarnName(yarnName);
        entity.setColour(colour);

        YarnMaster saved = yarnMasterRepository.save(entity);
        auditService.recordCreate(RESOURCE, saved.getUid(), describe(saved));
        log.info("Yarn created: uid={}, yarnName={}, colour={}", saved.getUid(),
                saved.getYarnName(),
                saved.getColour().getColourName());

        return yarnMasterMapper.toResponse(saved);
    }

    public YarnMasterResponse getByUid(String uid) {
        YarnMaster entity = findByUid(uid);
        log.info("Yarn fetched: uid={}", uid);

        return yarnMasterMapper.toResponse(entity);
    }

    public List<YarnMasterResponse> getAll() {
        List<YarnMaster> all = yarnMasterRepository.findAll();
        log.info("All yarns fetched: count={}", all.size());

        return yarnMasterMapper.toResponseList(all);
    }

    @Transactional
    public YarnMasterResponse updateByUid(String uid, YarnMasterUpdateRequest request) {
        YarnMaster entity = findByUid(uid);

        // what the row will look like afterwards: whatever was sent, otherwise what is there
        String yarnName = request.yarnName() == null
                ? entity.getYarnName()
                : normalize(request.yarnName());
        ColourMaster colour = request.colourUid() == null
                ? entity.getColour()
                : findColour(request.colourUid());


        List<AuditChange> changes = new ArrayList<>();
        track("yarnName", entity.getYarnName(), yarnName, changes);
        trackLink("colour", entity.getColour(), colour, ColourMaster::getColourName, changes);
        if (changes.isEmpty()) {
            return yarnMasterMapper.toResponse(entity);
        }
        validateUnique(yarnName, colour, uid);

        entity.setYarnName(yarnName);
        entity.setColour(colour);
        auditService.recordUpdate(RESOURCE, uid, describe(entity), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        YarnMaster updated = yarnMasterRepository.saveAndFlush(entity);
        log.info("Yarn updated: uid={}, changedFields={}", uid, ChangeTracker.fieldNames(changes));

        return yarnMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        YarnMaster entity = findByUid(uid);

        auditService.recordDelete(RESOURCE, uid, describe(entity));
        yarnMasterRepository.delete(entity);
        log.info("Yarn deleted: uid={}, yarnName={}", uid, entity.getYarnName());
    }

    private YarnMaster findByUid(String uid) {
        return yarnMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private ColourMaster findColour(String uid) {
        return colourMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Colour", "uid", uid));
    }

    /**
     * The name alone can repeat, so the clash is looked for on the whole combination - and the
     * error names the whole combination too, otherwise it reads as though the name alone were
     * taken and whoever hit it would keep retrying with the same other fields.
     */
    private void validateUnique(String yarnName,
                                ColourMaster colour,
                                String excludeUid) {
        if (yarnMasterRepository.existsDuplicate(yarnName, colour, excludeUid)) {
            throw new DuplicateResourceException(RESOURCE, "yarnName + colour", yarnName
                    + " / " + colour.getColourName());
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

    // what an audit entry is filed under, e.g. "Cotton 2/20 / Ivory"
    private static String describe(YarnMaster entity) {
        return entity.getYarnName()
                + " / " + entity.getColour().getColourName();
    }

    // "  hand   loom " -> "hand loom"
    private static String normalize(String name) {
        return name.trim().replaceAll("\\s+", " ");
    }
}
