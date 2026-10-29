package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.SizeMasterMapper;
import D.A.P.ERP.payload.request.SizeMasterCreateRequest;
import D.A.P.ERP.payload.request.SizeMasterUpdateRequest;
import D.A.P.ERP.payload.response.SizeMasterResponse;
import D.A.P.ERP.repo.AccessoriesMasterRepository;
import D.A.P.ERP.repo.MiscellaneousMasterRepository;
import D.A.P.ERP.repo.SKUMasterRepository;
import D.A.P.ERP.repo.SubItemMasterRepository;
import D.A.P.ERP.repo.SizeMasterRepository;
import D.A.P.ERP.repo.UnitMasterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Sizes are stored exactly as they are sent. The name and the two areas were worked out here
 * once; they are plain fields now, so whatever the form sends is what is kept.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SizeMasterService extends BaseService {

    private static final String RESOURCE = "Size";

    private final SizeMasterRepository sizeMasterRepository;
    private final UnitMasterRepository unitMasterRepository;
    private final SKUMasterRepository skuMasterRepository;
    private final SubItemMasterRepository subItemMasterRepository;
    private final AccessoriesMasterRepository accessoriesMasterRepository;
    private final MiscellaneousMasterRepository miscellaneousMasterRepository;
    private final SizeMasterMapper sizeMasterMapper;
    private final AuditService auditService;

    @Transactional
    public SizeMasterResponse create(SizeMasterCreateRequest request) {
        String sizeName = request.sizeName().trim();
        validateUniqueName(sizeName);

        SizeMaster size = new SizeMaster();
        size.setUnit(findUnitByUid(request.unitUid()));
        size.setSizeName(sizeName);
        size.setLength(request.length());
        size.setWidth(request.width());
        size.setHeight(request.height());
        size.setRoundShape(Boolean.TRUE.equals(request.roundShape()));
        size.setShrinkPercent(request.shrinkPercent());
        size.setSqMeter(request.sqMeter());
        size.setSqFt(request.sqFt());

        SizeMaster saved = sizeMasterRepository.save(size);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getSizeName());
        log.info("Size created: uid={}, sizeName={}", saved.getUid(), saved.getSizeName());

        return sizeMasterMapper.toResponse(saved);
    }

    public SizeMasterResponse getByUid(String uid) {
        SizeMaster size = findByUid(uid);
        log.info("Size fetched: uid={}", uid);

        return sizeMasterMapper.toResponse(size);
    }

    public List<SizeMasterResponse> getAll() {
        List<SizeMaster> sizes = sizeMasterRepository.findAll();
        log.info("All sizes fetched: count={}", sizes.size());

        return sizeMasterMapper.toResponseList(sizes);
    }

    @Transactional
    public SizeMasterResponse updateByUid(String uid, SizeMasterUpdateRequest request) {
        SizeMaster size = findByUid(uid);
        List<AuditChange> changes = new ArrayList<>();

        if (request.unitUid() != null && !request.unitUid().equals(size.getUnit().getUid())) {
            UnitMaster newUnit = findUnitByUid(request.unitUid());
            changes.add(new AuditChange("unit", size.getUnit().getUnitName(), newUnit.getUnitName()));
            size.setUnit(newUnit);
        }
        if (request.sizeName() != null) {
            String newName = request.sizeName().trim();
            if (!newName.equals(size.getSizeName())) {
                // a rename that only changes case still belongs to this row, so it is no duplicate
                if (!newName.equalsIgnoreCase(size.getSizeName())) {
                    validateUniqueName(newName);
                }
                changes.add(new AuditChange("sizeName", size.getSizeName(), newName));
                size.setSizeName(newName);
            }
        }
        applyNumber("length", request.length(), size.getLength(), size::setLength, changes);
        applyNumber("width", request.width(), size.getWidth(), size::setWidth, changes);
        applyNumber("height", request.height(), size.getHeight(), size::setHeight, changes);
        applyNumber("shrinkPercent", request.shrinkPercent(), size.getShrinkPercent(), size::setShrinkPercent, changes);
        applyNumber("sqMeter", request.sqMeter(), size.getSqMeter(), size::setSqMeter, changes);
        applyNumber("sqFt", request.sqFt(), size.getSqFt(), size::setSqFt, changes);
        if (request.roundShape() != null && request.roundShape() != size.isRoundShape()) {
            changes.add(new AuditChange("roundShape", size.isRoundShape(), request.roundShape()));
            size.setRoundShape(request.roundShape());
        }
        if (changes.isEmpty()) {
            return sizeMasterMapper.toResponse(size);
        }

        auditService.recordUpdate(RESOURCE, uid, size.getSizeName(), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        SizeMaster updated = sizeMasterRepository.saveAndFlush(size);
        log.info("Size updated: uid={}, sizeName={}, changedFields={}", uid, updated.getSizeName(),
                changes.stream().map(AuditChange::getFieldName).toList());

        return sizeMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        SizeMaster size = findByUid(uid);
        if (skuMasterRepository.existsBySize(size)) {
            throw new BadRequestException("Cannot delete size " + size.getSizeName() + " because SKUs use it");
        }
        if (subItemMasterRepository.existsBySize(size)) {
            throw new BadRequestException("Cannot delete size " + size.getSizeName()
                    + " because sub items use it");
        }
        if (accessoriesMasterRepository.existsBySize(size)) {
            throw new BadRequestException("Cannot delete size " + size.getSizeName()
                    + " because accessories use it");
        }
        if (miscellaneousMasterRepository.existsBySize(size)) {
            throw new BadRequestException("Cannot delete size " + size.getSizeName()
                    + " because miscellaneous items use it");
        }

        auditService.recordDelete(RESOURCE, uid, size.getSizeName());
        sizeMasterRepository.delete(size);
        log.info("Size deleted: uid={}, sizeName={}", uid, size.getSizeName());
    }

    private void validateUniqueName(String sizeName) {
        if (sizeMasterRepository.existsBySizeNameIgnoreCase(sizeName)) {
            throw new DuplicateResourceException(RESOURCE, "sizeName", sizeName);
        }
    }

    private static void applyNumber(String fieldName, BigDecimal newValue, BigDecimal oldValue,
                                    Consumer<BigDecimal> setter, List<AuditChange> changes) {
        if (newValue == null || (oldValue != null && oldValue.compareTo(newValue) == 0)) {
            return;
        }
        changes.add(new AuditChange(fieldName, plainOrNull(oldValue), plain(newValue)));
        setter.accept(newValue);
    }

    private SizeMaster findByUid(String uid) {
        return sizeMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private UnitMaster findUnitByUid(String unitUid) {
        return unitMasterRepository.findByUid(unitUid)
                .orElseThrow(() -> new ResourceNotFoundException("Unit", "uid", unitUid));
    }

    // 120.000 -> "120", 0.500 -> "0.5"
    private static String plain(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }

    private static String plainOrNull(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }
}
