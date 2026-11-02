package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.entity.YarnGroupMaster;
import D.A.P.ERP.entity.YarnMaster;
import D.A.P.ERP.entity.core.BaseEntity;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.YarnMasterMapper;
import D.A.P.ERP.payload.request.YarnMasterCreateRequest;
import D.A.P.ERP.payload.request.YarnMasterUpdateRequest;
import D.A.P.ERP.payload.response.YarnMasterResponse;
import D.A.P.ERP.repo.BomRepository;
import D.A.P.ERP.repo.ColourMasterRepository;
import D.A.P.ERP.repo.UnitMasterRepository;
import D.A.P.ERP.repo.SubItemBomRepository;
import D.A.P.ERP.repo.YarnGroupMasterRepository;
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
    private final UnitMasterRepository unitMasterRepository;
    private final YarnGroupMasterRepository yarnGroupMasterRepository;
    private final YarnMasterMapper yarnMasterMapper;
    private final BomRepository bomRepository;
    private final SubItemBomRepository subItemBomRepository;
    private final AuditService auditService;

    @Transactional
    public YarnMasterResponse create(YarnMasterCreateRequest request) {
        String yarnName = normalize(request.yarnName());
        String code = trimToNull(request.code());
        validateUniqueCode(code);
        ColourMaster colour = findColour(request.colourUid());
        UnitMaster unit = request.unitUid() == null ? null : findUnit(request.unitUid());
        YarnGroupMaster yarnGroup = request.yarnGroupUid() == null ? null : findYarnGroup(request.yarnGroupUid());

        validateUnique(yarnName, colour, unit, yarnGroup, null);

        YarnMaster entity = new YarnMaster();
        entity.setYarnName(yarnName);
        entity.setCode(code);
        entity.setColour(colour);
        entity.setUnit(unit);
        entity.setYarnGroup(yarnGroup);
        // a row is active unless it is explicitly created switched off
        entity.setStatus(!Boolean.FALSE.equals(request.status()));

        YarnMaster saved = yarnMasterRepository.save(entity);
        auditService.recordCreate(RESOURCE, saved.getUid(), describe(saved));
        log.info("Yarn created: uid={}, yarnName={}, code={}, colour={}, unit={}, yarnGroup={}, status={}", saved.getUid(),
                saved.getYarnName(),
                saved.getCode(),
                saved.getColour().getColourName(),
                label(saved.getUnit(), UnitMaster::getUnitName),
                label(saved.getYarnGroup(), YarnGroupMaster::getGroupName),
                saved.isStatus());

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
        String code = request.code() == null
                ? entity.getCode()
                : trimToNull(request.code());
        ColourMaster colour = request.colourUid() == null
                ? entity.getColour()
                : findColour(request.colourUid());
        UnitMaster unit = request.unitUid() == null
                ? entity.getUnit()
                : findUnit(request.unitUid());
        YarnGroupMaster yarnGroup = request.yarnGroupUid() == null
                ? entity.getYarnGroup()
                : findYarnGroup(request.yarnGroupUid());


        List<AuditChange> changes = new ArrayList<>();
        track("yarnName", entity.getYarnName(), yarnName, changes);
        track("code", entity.getCode(), code, changes);
        trackLink("colour", entity.getColour(), colour, ColourMaster::getColourName, changes);
        trackLink("unit", entity.getUnit(), unit, UnitMaster::getUnitName, changes);
        trackLink("yarnGroup", entity.getYarnGroup(), yarnGroup, YarnGroupMaster::getGroupName, changes);
        if (request.status() != null && request.status() != entity.isStatus()) {
            changes.add(new AuditChange("status", entity.isStatus(), request.status()));
        }
        if (changes.isEmpty()) {
            return yarnMasterMapper.toResponse(entity);
        }
        validateUnique(yarnName, colour, unit, yarnGroup, uid);
        // the code is unique on its own, so it is checked apart from the combination
        if (code != null && !code.equalsIgnoreCase(entity.getCode())) {
            validateUniqueCode(code);
        }

        entity.setYarnName(yarnName);
        entity.setCode(code);
        entity.setColour(colour);
        entity.setUnit(unit);
        entity.setYarnGroup(yarnGroup);
        if (request.status() != null) {
            entity.setStatus(request.status());
        }
        auditService.recordUpdate(RESOURCE, uid, describe(entity), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        YarnMaster updated = yarnMasterRepository.saveAndFlush(entity);
        log.info("Yarn updated: uid={}, changedFields={}", uid, ChangeTracker.fieldNames(changes));

        return yarnMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        YarnMaster entity = findByUid(uid);

        // a SKU's BOM or a sub item's BOM may list it
        if (bomRepository.isYarnUsed(entity) || subItemBomRepository.isYarnUsed(entity)) {
            throw new BadRequestException("Cannot delete yarn " + entity.getYarnName()
                    + " because BOMs use it");
        }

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

    private UnitMaster findUnit(String uid) {
        return unitMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Unit", "uid", uid));
    }

    private YarnGroupMaster findYarnGroup(String uid) {
        return yarnGroupMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Yarn group", "uid", uid));
    }

    /**
     * The name alone can repeat, so the clash is looked for on the whole combination - and the
     * error names the whole combination too, otherwise it reads as though the name alone were
     * taken and whoever hit it would keep retrying with the same other fields.
     */
    private void validateUnique(String yarnName,
                                ColourMaster colour,
                                UnitMaster unit,
                                YarnGroupMaster yarnGroup,
                                String excludeUid) {
        if (yarnMasterRepository.existsDuplicate(yarnName, colour, unit, yarnGroup, excludeUid)) {
            throw new DuplicateResourceException(RESOURCE, "yarnName + colour + unit + yarnGroup", yarnName
                    + " / " + colour.getColourName()
                    + " / " + label(unit, UnitMaster::getUnitName)
                    + " / " + label(yarnGroup, YarnGroupMaster::getGroupName));
        }
    }

    // a row may carry no code, and any number of them may leave it out
    private void validateUniqueCode(String code) {
        if (code != null && yarnMasterRepository.existsByCodeIgnoreCase(code)) {
            throw new DuplicateResourceException(RESOURCE, "code", code);
        }
    }

    // a code sent as blank counts as no code at all
    private static String trimToNull(String code) {
        if (code == null) {
            return null;
        }
        String trimmed = code.trim();
        return trimmed.isEmpty() ? null : trimmed;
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

    // what an audit entry is filed under, e.g. "Cotton 2/20 / Ivory / KG / Cotton"
    private static String describe(YarnMaster entity) {
        return entity.getYarnName()
                + " / " + entity.getColour().getColourName()
                + " / " + label(entity.getUnit(), UnitMaster::getUnitName)
                + " / " + label(entity.getYarnGroup(), YarnGroupMaster::getGroupName);
    }

    // "  hand   loom " -> "hand loom"
    private static String normalize(String name) {
        return name.trim().replaceAll("\\s+", " ");
    }
}
