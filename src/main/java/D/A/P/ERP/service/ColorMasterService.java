package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.ColorMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.ColorMasterMapper;
import D.A.P.ERP.payload.request.ColorMasterCreateRequest;
import D.A.P.ERP.payload.request.ColorMasterUpdateRequest;
import D.A.P.ERP.payload.response.ColorMasterResponse;
import D.A.P.ERP.repo.ItemMasterRepository;
import D.A.P.ERP.repo.ColorMasterRepository;
import D.A.P.ERP.payload.request.BulkUpdateItem;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ColorMasterService extends BaseService {

    private static final String RESOURCE = "Color";

    private final ColorMasterRepository colorRepository;
    private final ItemMasterRepository itemMasterRepository;
    private final ColorMasterMapper colorMapper;
    private final AuditService auditService;

    @Transactional
    public ColorMasterResponse create(ColorMasterCreateRequest request) {
        String colorName = normalize(request.colorName());
        validateUniqueColorName(colorName);

        ColorMaster color = new ColorMaster();
        color.setColorName(colorName);
        // a color is active unless it is explicitly created switched off
        color.setStatus(!Boolean.FALSE.equals(request.status()));

        ColorMaster saved = colorRepository.save(color);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getColorName());
        log.info("Color created: uid={}, colorName={}", saved.getUid(), saved.getColorName());

        return colorMapper.toResponse(saved);
    }

    public ColorMasterResponse getByUid(String uid) {
        ColorMaster color = findByUid(uid);
        log.info("Color fetched: uid={}", uid);

        return colorMapper.toResponse(color);
    }

    public List<ColorMasterResponse> getAll() {
        List<ColorMaster> colors = colorRepository.findAll();
        log.info("All colors fetched: count={}", colors.size());

        return colorMapper.toResponseList(colors);
    }

    @Transactional
    public ColorMasterResponse updateByUid(String uid, ColorMasterUpdateRequest request) {
        ColorMaster color = findByUid(uid);
        List<AuditChange> changes = new ArrayList<>();

        if (request.colorName() != null) {
            String oldName = color.getColorName();
            String newName = normalize(request.colorName());
            if (!newName.equals(oldName)) {
                // a rename that only changes case still belongs to this row, so it is not a duplicate
                if (!newName.equalsIgnoreCase(oldName)) {
                    validateUniqueColorName(newName);
                }
                changes.add(new AuditChange("colorName", oldName, newName));
                color.setColorName(newName);
            }
        }
        if (request.status() != null && request.status() != color.isStatus()) {
            changes.add(new AuditChange("status", color.isStatus(), request.status()));
            color.setStatus(request.status());
        }
        if (changes.isEmpty()) {
            return colorMapper.toResponse(color);
        }

        auditService.recordUpdate(RESOURCE, uid, color.getColorName(), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        ColorMaster updated = colorRepository.saveAndFlush(color);
        log.info("Color updated: uid={}, colorName={}, changedFields={}", uid, updated.getColorName(),
                changes.stream().map(AuditChange::getFieldName).toList());

        return colorMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        ColorMaster color = findByUid(uid);
        if (itemMasterRepository.existsByColor(color)) {
            throw new BadRequestException("Cannot delete color " + color.getColorName()
                    + " because items use it; switch it off instead");
        }

        auditService.recordDelete(RESOURCE, uid, color.getColorName());
        colorRepository.delete(color);
        log.info("Color deleted: uid={}, colorName={}", uid, color.getColorName());
    }

    /**
     * The color with this uid, or a 404. Also how the item master resolves its link.
     */
    public ColorMaster findByUid(String uid) {
        return colorRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private void validateUniqueColorName(String colorName) {
        if (colorRepository.existsByColorNameIgnoreCase(colorName)) {
            throw new DuplicateResourceException(RESOURCE, "colorName", colorName);
        }
    }

    // bulk: the single create / update / delete, row by row, in one transaction - all rows or none

    @Transactional
    public List<ColorMasterResponse> createAll(List<ColorMasterCreateRequest> rows) {
        // nothing unique may repeat inside the request; checked before anything is saved
        Bulk.requireNoRepeats(rows, Bulk.field("colorName", ColorMasterCreateRequest::colorName));
        List<ColorMasterResponse> saved = Bulk.create(rows, this::create);
        log.info("Color bulk created: count={}", saved.size());
        return saved;
    }

    @Transactional
    public List<ColorMasterResponse> updateAll(List<BulkUpdateItem<ColorMasterUpdateRequest>> rows) {
        Bulk.requireNoRepeatsInUpdates(rows, Bulk.field("colorName", ColorMasterUpdateRequest::colorName));
        List<ColorMasterResponse> saved = Bulk.update(rows, this::updateByUid);
        log.info("Color bulk updated: count={}", saved.size());
        return saved;
    }

    @Transactional
    public int deleteAll(List<String> uids) {
        int deleted = Bulk.delete(uids, this::deleteByUid);
        log.info("Color bulk deleted: count={}", deleted);
        return deleted;
    }
}
