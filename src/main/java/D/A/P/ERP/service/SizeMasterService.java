package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.SizeMasterMapper;
import D.A.P.ERP.payload.request.SizeMasterCreateRequest;
import D.A.P.ERP.payload.request.SizeMasterUpdateRequest;
import D.A.P.ERP.payload.response.SizeMasterResponse;
import D.A.P.ERP.repo.SKUMasterRepository;
import D.A.P.ERP.repo.SizeMasterRepository;
import D.A.P.ERP.repo.UnitMasterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SizeMasterService extends BaseService {

    private static final String RESOURCE = "Size";

    // one square foot in square metres, exactly
    private static final BigDecimal SQ_METERS_PER_SQ_FOOT = new BigDecimal("0.09290304");
    private static final BigDecimal TWO = new BigDecimal("2");
    private static final BigDecimal PI = new BigDecimal("3.14159265358979323846");
    private static final int AREA_SCALE = 6;

    private final SizeMasterRepository sizeMasterRepository;
    private final UnitMasterRepository unitMasterRepository;
    private final SKUMasterRepository skuMasterRepository;
    private final SizeMasterMapper sizeMasterMapper;
    private final AuditService auditService;

    @Transactional
    public SizeMasterResponse create(SizeMasterCreateRequest request) {
        SizeMaster size = new SizeMaster();
        size.setUnit(findUnitByUid(request.unitUid()));
        size.setLength(request.length());
        size.setWidth(request.width());
        size.setHeight(request.height());
        size.setRoundShape(Boolean.TRUE.equals(request.roundShape()));
        size.setShrinkPercent(request.shrinkPercent());
        recalculate(size);

        SizeMaster saved = sizeMasterRepository.save(size);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getSizeName());
        log.info("Size created: uid={}, sizeName={}, sqMeter={}, sqFt={}", saved.getUid(), saved.getSizeName(),
                saved.getSqMeter(), saved.getSqFt());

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
        applyNumber("length", request.length(), size.getLength(), size::setLength, changes);
        applyNumber("width", request.width(), size.getWidth(), size::setWidth, changes);
        applyNumber("height", request.height(), size.getHeight(), size::setHeight, changes);
        applyNumber("shrinkPercent", request.shrinkPercent(), size.getShrinkPercent(), size::setShrinkPercent, changes);
        if (request.roundShape() != null && request.roundShape() != size.isRoundShape()) {
            changes.add(new AuditChange("roundShape", size.isRoundShape(), request.roundShape()));
            size.setRoundShape(request.roundShape());
        }
        if (changes.isEmpty()) {
            return sizeMasterMapper.toResponse(size);
        }

        // the name and the areas follow the measurements, so they are built again every time
        String oldName = size.getSizeName();
        BigDecimal oldSqMeter = size.getSqMeter();
        BigDecimal oldSqFt = size.getSqFt();
        recalculate(size);
        addIfChanged("sizeName", oldName, size.getSizeName(), changes);
        addIfChanged("sqMeter", oldSqMeter, size.getSqMeter(), changes);
        addIfChanged("sqFt", oldSqFt, size.getSqFt(), changes);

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

        auditService.recordDelete(RESOURCE, uid, size.getSizeName());
        sizeMasterRepository.delete(size);
        log.info("Size deleted: uid={}, sizeName={}", uid, size.getSizeName());
    }

    /**
     * Builds the name and both areas from the unit and the measurements.
     */
    private void recalculate(SizeMaster size) {
        size.setSizeName(buildSizeName(size));
        size.setSqMeter(calculateSqMeter(size));
        size.setSqFt(size.getSqMeter() == null ? null
                : size.getSqMeter().divide(SQ_METERS_PER_SQ_FOOT, AREA_SCALE, RoundingMode.HALF_UP));
    }

    /**
     * "120 x 180 CM", with the height added when there is one, and "90 CM Round" for a round size.
     */
    private static String buildSizeName(SizeMaster size) {
        String unitName = size.getUnit().getUnitName();
        if (size.isRoundShape()) {
            return plain(size.getLength()) + " " + unitName + " Round";
        }

        StringBuilder name = new StringBuilder(plain(size.getLength())).append(" x ").append(plain(size.getWidth()));
        if (isPositive(size.getHeight())) {
            name.append(" x ").append(plain(size.getHeight()));
        }
        return name.append(" ").append(unitName).toString();
    }

    /**
     * Length times width, or the area of a circle whose diameter is the length when the size is
     * round. Null when the unit has no metersPerUnit, because then nothing can be converted.
     */
    private static BigDecimal calculateSqMeter(SizeMaster size) {
        BigDecimal metersPerUnit = size.getUnit().getMetersPerUnit();
        if (metersPerUnit == null) {
            return null;
        }

        if (size.isRoundShape()) {
            if (!isPositive(size.getLength())) {
                return BigDecimal.ZERO.setScale(AREA_SCALE, RoundingMode.HALF_UP);
            }
            BigDecimal radius = size.getLength().multiply(metersPerUnit).divide(TWO, MathContext.DECIMAL64);
            return PI.multiply(radius).multiply(radius).setScale(AREA_SCALE, RoundingMode.HALF_UP);
        }

        if (!isPositive(size.getLength()) || !isPositive(size.getWidth())) {
            return BigDecimal.ZERO.setScale(AREA_SCALE, RoundingMode.HALF_UP);
        }
        return size.getLength().multiply(metersPerUnit)
                .multiply(size.getWidth().multiply(metersPerUnit))
                .setScale(AREA_SCALE, RoundingMode.HALF_UP);
    }

    private static void applyNumber(String fieldName, BigDecimal newValue, BigDecimal oldValue,
                                    java.util.function.Consumer<BigDecimal> setter, List<AuditChange> changes) {
        if (newValue == null || (oldValue != null && oldValue.compareTo(newValue) == 0)) {
            return;
        }
        changes.add(new AuditChange(fieldName, plainOrNull(oldValue), plain(newValue)));
        setter.accept(newValue);
    }

    private static void addIfChanged(String fieldName, Object oldValue, Object newValue, List<AuditChange> changes) {
        if (!Objects.equals(String.valueOf(oldValue), String.valueOf(newValue))) {
            changes.add(new AuditChange(fieldName, oldValue, newValue));
        }
    }

    private SizeMaster findByUid(String uid) {
        return sizeMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private UnitMaster findUnitByUid(String unitUid) {
        UnitMaster unit = unitMasterRepository.findByUid(unitUid)
                .orElseThrow(() -> new ResourceNotFoundException("Unit", "uid", unitUid));
        if (unit.getUnitName().isBlank()) {
            throw new BadRequestException("Unit " + unitUid + " has no name");
        }
        return unit;
    }

    private static boolean isPositive(BigDecimal value) {
        return value != null && value.compareTo(BigDecimal.ZERO) > 0;
    }

    // 120.000 -> "120", 0.500 -> "0.5", null -> "0"
    private static String plain(BigDecimal value) {
        return value == null ? "0" : value.stripTrailingZeros().toPlainString();
    }

    private static String plainOrNull(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }
}
