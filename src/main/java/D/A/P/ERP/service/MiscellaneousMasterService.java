package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.MiscellaneousMaster;
import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.entity.core.BaseEntity;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.MiscellaneousMasterMapper;
import D.A.P.ERP.payload.request.MiscellaneousMasterCreateRequest;
import D.A.P.ERP.payload.request.MiscellaneousMasterUpdateRequest;
import D.A.P.ERP.payload.response.MiscellaneousMasterResponse;
import D.A.P.ERP.repo.ColourMasterRepository;
import D.A.P.ERP.repo.MiscellaneousMasterRepository;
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
public class MiscellaneousMasterService extends BaseService {

    private static final String RESOURCE = "Miscellaneous item";

    private final MiscellaneousMasterRepository miscellaneousMasterRepository;
    private final SizeMasterRepository sizeMasterRepository;
    private final ColourMasterRepository colourMasterRepository;
    private final MiscellaneousMasterMapper miscellaneousMasterMapper;
    private final AuditService auditService;

    @Transactional
    public MiscellaneousMasterResponse create(MiscellaneousMasterCreateRequest request) {
        String itemName = normalize(request.itemName());

        SizeMaster size = request.sizeUid() == null ? null : findSize(request.sizeUid());
        ColourMaster colour = request.colourUid() == null ? null : findColour(request.colourUid());

        validateUnique(itemName, size, colour, null);

        MiscellaneousMaster entity = new MiscellaneousMaster();
        entity.setItemName(itemName);
        entity.setSize(size);
        entity.setColour(colour);

        MiscellaneousMaster saved = miscellaneousMasterRepository.save(entity);
        auditService.recordCreate(RESOURCE, saved.getUid(), describe(saved));
        log.info("Miscellaneous item created: uid={}, itemName={}, size={}, colour={}", saved.getUid(),
                saved.getItemName(),
                label(saved.getSize(), SizeMaster::getSizeName),
                label(saved.getColour(), ColourMaster::getColourName));

        return miscellaneousMasterMapper.toResponse(saved);
    }

    public MiscellaneousMasterResponse getByUid(String uid) {
        MiscellaneousMaster entity = findByUid(uid);
        log.info("Miscellaneous item fetched: uid={}", uid);

        return miscellaneousMasterMapper.toResponse(entity);
    }

    public List<MiscellaneousMasterResponse> getAll() {
        List<MiscellaneousMaster> all = miscellaneousMasterRepository.findAll();
        log.info("All miscellaneous items fetched: count={}", all.size());

        return miscellaneousMasterMapper.toResponseList(all);
    }

    @Transactional
    public MiscellaneousMasterResponse updateByUid(String uid, MiscellaneousMasterUpdateRequest request) {
        MiscellaneousMaster entity = findByUid(uid);

        // what the row will look like afterwards: whatever was sent, otherwise what is there
        String itemName = request.itemName() == null
                ? entity.getItemName()
                : normalize(request.itemName());

        SizeMaster size = request.sizeUid() == null
                ? entity.getSize()
                : findSize(request.sizeUid());
        ColourMaster colour = request.colourUid() == null
                ? entity.getColour()
                : findColour(request.colourUid());


        List<AuditChange> changes = new ArrayList<>();
        track("itemName", entity.getItemName(), itemName, changes);
        trackLink("size", entity.getSize(), size, SizeMaster::getSizeName, changes);
        trackLink("colour", entity.getColour(), colour, ColourMaster::getColourName, changes);
        if (changes.isEmpty()) {
            return miscellaneousMasterMapper.toResponse(entity);
        }
        validateUnique(itemName, size, colour, uid);

        entity.setItemName(itemName);
        entity.setSize(size);
        entity.setColour(colour);
        auditService.recordUpdate(RESOURCE, uid, describe(entity), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        MiscellaneousMaster updated = miscellaneousMasterRepository.saveAndFlush(entity);
        log.info("Miscellaneous item updated: uid={}, changedFields={}", uid, ChangeTracker.fieldNames(changes));

        return miscellaneousMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        MiscellaneousMaster entity = findByUid(uid);

        auditService.recordDelete(RESOURCE, uid, describe(entity));
        miscellaneousMasterRepository.delete(entity);
        log.info("Miscellaneous item deleted: uid={}, itemName={}", uid, entity.getItemName());
    }

    private MiscellaneousMaster findByUid(String uid) {
        return miscellaneousMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private SizeMaster findSize(String uid) {
        return sizeMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Size", "uid", uid));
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
    private void validateUnique(String itemName,
                                SizeMaster size,
                                ColourMaster colour,
                                String excludeUid) {
        if (miscellaneousMasterRepository.existsDuplicate(itemName, size, colour, excludeUid)) {
            throw new DuplicateResourceException(RESOURCE, "itemName + size + colour", itemName
                    + " / " + label(size, SizeMaster::getSizeName)
                    + " / " + label(colour, ColourMaster::getColourName));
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

    // what an audit entry is filed under, e.g. "Carton Box / 24 x 18 IN / Brown"
    private static String describe(MiscellaneousMaster entity) {
        return entity.getItemName()
                + " / " + label(entity.getSize(), SizeMaster::getSizeName)
                + " / " + label(entity.getColour(), ColourMaster::getColourName);
    }

    // "  hand   loom " -> "hand loom"
    private static String normalize(String name) {
        return name.trim().replaceAll("\\s+", " ");
    }
}
