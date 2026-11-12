package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.MaterialTypeMaster;
import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.entity.SubItemMaster;
import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.entity.core.BaseEntity;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.SubItemMasterMapper;
import D.A.P.ERP.payload.request.SubItemMasterCreateRequest;
import D.A.P.ERP.payload.request.SubItemMasterUpdateRequest;
import D.A.P.ERP.payload.response.SubItemMasterResponse;
import D.A.P.ERP.repo.BomRepository;
import D.A.P.ERP.repo.ColourMasterRepository;
import D.A.P.ERP.repo.MaterialTypeMasterRepository;
import D.A.P.ERP.repo.SizeMasterRepository;
import D.A.P.ERP.repo.SubItemBomRepository;
import D.A.P.ERP.repo.SubItemMasterRepository;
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
public class SubItemMasterService extends BaseService {

    private static final String RESOURCE = "Sub item";

    private final SubItemMasterRepository subItemMasterRepository;
    private final ColourMasterRepository colourMasterRepository;
    private final SizeMasterRepository sizeMasterRepository;
    private final MaterialTypeMasterRepository materialTypeMasterRepository;
    private final UnitMasterRepository unitMasterRepository;
    private final SubItemMasterMapper subItemMasterMapper;
    private final BomRepository bomRepository;
    private final SubItemBomRepository subItemBomRepository;
    private final AuditService auditService;

    @Transactional
    public SubItemMasterResponse create(SubItemMasterCreateRequest request) {
        String itemName = normalize(request.itemName());

        ColourMaster colour = findColour(request.colourUid());
        SizeMaster size = findSize(request.sizeUid());
        MaterialTypeMaster materialType = findMaterialType(request.materialTypeUid());
        UnitMaster unit = request.unitUid() == null ? null : findUnit(request.unitUid());

        validateUnique(itemName, colour, size, materialType, unit, null);

        SubItemMaster entity = new SubItemMaster();
        entity.setItemName(itemName);
        entity.setColour(colour);
        entity.setSize(size);
        entity.setMaterialType(materialType);
        entity.setUnit(unit);
        // a row is active unless it is explicitly created switched off
        entity.setStatus(!Boolean.FALSE.equals(request.status()));

        SubItemMaster saved = subItemMasterRepository.save(entity);
        auditService.recordCreate(RESOURCE, saved.getUid(), describe(saved));
        log.info("Sub item created: uid={}, itemName={}, colour={}, size={}, materialType={}, unit={}, status={}", saved.getUid(),
                saved.getItemName(),
                saved.getColour().getColourName(),
                saved.getSize().getSizeName(),
                saved.getMaterialType().getMaterialTypeName(),
                label(saved.getUnit(), UnitMaster::getUnitName),
                saved.isStatus());

        return subItemMasterMapper.toResponse(saved);
    }

    public SubItemMasterResponse getByUid(String uid) {
        SubItemMaster entity = findByUid(uid);
        log.info("Sub item fetched: uid={}", uid);

        return subItemMasterMapper.toResponse(entity);
    }

    public List<SubItemMasterResponse> getAll() {
        List<SubItemMaster> all = subItemMasterRepository.findAll();
        log.info("All sub items fetched: count={}", all.size());

        return subItemMasterMapper.toResponseList(all);
    }

    @Transactional
    public SubItemMasterResponse updateByUid(String uid, SubItemMasterUpdateRequest request) {
        SubItemMaster entity = findByUid(uid);

        // what the row will look like afterwards: whatever was sent, otherwise what is there
        String itemName = request.itemName() == null
                ? entity.getItemName()
                : normalize(request.itemName());

        ColourMaster colour = request.colourUid() == null
                ? entity.getColour()
                : findColour(request.colourUid());
        SizeMaster size = request.sizeUid() == null
                ? entity.getSize()
                : findSize(request.sizeUid());
        MaterialTypeMaster materialType = request.materialTypeUid() == null
                ? entity.getMaterialType()
                : findMaterialType(request.materialTypeUid());
        UnitMaster unit = request.unitUid() == null
                ? entity.getUnit()
                : findUnit(request.unitUid());


        List<AuditChange> changes = new ArrayList<>();
        track("itemName", entity.getItemName(), itemName, changes);
        trackLink("colour", entity.getColour(), colour, ColourMaster::getColourName, changes);
        trackLink("size", entity.getSize(), size, SizeMaster::getSizeName, changes);
        trackLink("materialType", entity.getMaterialType(), materialType, MaterialTypeMaster::getMaterialTypeName, changes);
        trackLink("unit", entity.getUnit(), unit, UnitMaster::getUnitName, changes);
        if (request.status() != null && request.status() != entity.isStatus()) {
            changes.add(new AuditChange("status", entity.isStatus(), request.status()));
        }
        if (changes.isEmpty()) {
            return subItemMasterMapper.toResponse(entity);
        }
        validateUnique(itemName, colour, size, materialType, unit, uid);

        entity.setItemName(itemName);
        entity.setColour(colour);
        entity.setSize(size);
        entity.setMaterialType(materialType);
        entity.setUnit(unit);
        if (request.status() != null) {
            entity.setStatus(request.status());
        }
        auditService.recordUpdate(RESOURCE, uid, describe(entity), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        SubItemMaster updated = subItemMasterRepository.saveAndFlush(entity);
        log.info("Sub item updated: uid={}, changedFields={}", uid, ChangeTracker.fieldNames(changes));

        return subItemMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        SubItemMaster entity = findByUid(uid);

        // a SKU's BOM or another sub item's BOM may list it
        if (bomRepository.isSubItemUsed(entity) || subItemBomRepository.isSubItemUsed(entity)) {
            throw new BadRequestException("Cannot delete sub item " + entity.getItemName()
                    + " because BOMs use it");
        }
        // and it may be made of something itself, which is a BOM of its own to clear up first
        if (subItemBomRepository.existsBySubItem(entity)) {
            throw new BadRequestException("Cannot delete sub item " + entity.getItemName()
                    + " because it has a BOM of its own; delete that BOM first");
        }

        auditService.recordDelete(RESOURCE, uid, describe(entity));
        subItemMasterRepository.delete(entity);
        log.info("Sub item deleted: uid={}, itemName={}", uid, entity.getItemName());
    }

    private SubItemMaster findByUid(String uid) {
        return subItemMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private ColourMaster findColour(String uid) {
        return colourMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Colour", "uid", uid));
    }

    private SizeMaster findSize(String uid) {
        return sizeMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Size", "uid", uid));
    }

    private MaterialTypeMaster findMaterialType(String uid) {
        return materialTypeMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Material type", "uid", uid));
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
    private void validateUnique(String itemName,
                                ColourMaster colour,
                                SizeMaster size,
                                MaterialTypeMaster materialType,
                                UnitMaster unit,
                                String excludeUid) {
        if (subItemMasterRepository.existsDuplicate(itemName, colour, size, materialType, unit, excludeUid)) {
            throw new DuplicateResourceException(RESOURCE, "itemName + colour + size + materialType + unit", itemName
                    + " / " + colour.getColourName()
                    + " / " + size.getSizeName()
                    + " / " + materialType.getMaterialTypeName()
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

    // what an audit entry is filed under, e.g. "Cotton Tape / Ivory / 120 x 180 CM / Rug / MTR"
    private static String describe(SubItemMaster entity) {
        return entity.getItemName()
                + " / " + entity.getColour().getColourName()
                + " / " + entity.getSize().getSizeName()
                + " / " + entity.getMaterialType().getMaterialTypeName()
                + " / " + label(entity.getUnit(), UnitMaster::getUnitName);
    }

    // "  hand   loom " -> "hand loom"
    private static String normalize(String name) {
        return name.trim().replaceAll("\\s+", " ");
    }
}
