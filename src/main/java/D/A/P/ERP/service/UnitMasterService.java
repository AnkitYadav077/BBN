package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.UnitMasterMapper;
import D.A.P.ERP.payload.request.UnitMasterCreateRequest;
import D.A.P.ERP.payload.request.UnitMasterUpdateRequest;
import D.A.P.ERP.payload.response.UnitMasterResponse;
import D.A.P.ERP.repo.SubItemMasterRepository;
import D.A.P.ERP.repo.YarnMasterRepository;
import D.A.P.ERP.repo.AccessoriesMasterRepository;
import D.A.P.ERP.repo.SKUMasterRepository;
import D.A.P.ERP.repo.SizeMasterRepository;
import D.A.P.ERP.repo.UnitMasterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UnitMasterService extends BaseService {

    private static final String RESOURCE = "Unit";

    /**
     * Filled in when a well known unit is created without its own factor, so the common units
     * work straight away. Anything else has to be given a factor by hand to get areas.
     */
    private static final Map<String, String> KNOWN_METERS_PER_UNIT = Map.ofEntries(
            Map.entry("MM", "0.001"), Map.entry("MILLIMETER", "0.001"), Map.entry("MILLIMETRE", "0.001"),
            Map.entry("CM", "0.01"), Map.entry("CENTIMETER", "0.01"), Map.entry("CENTIMETRE", "0.01"),
            Map.entry("M", "1"), Map.entry("MTR", "1"), Map.entry("METER", "1"), Map.entry("METRE", "1"),
            Map.entry("IN", "0.0254"), Map.entry("INCH", "0.0254"), Map.entry("INCHES", "0.0254"),
            Map.entry("FT", "0.3048"), Map.entry("FEET", "0.3048"), Map.entry("FOOT", "0.3048"),
            Map.entry("YD", "0.9144"), Map.entry("YARD", "0.9144"));

    private final UnitMasterRepository unitMasterRepository;
    private final SizeMasterRepository sizeMasterRepository;
    private final SKUMasterRepository skuMasterRepository;
    private final AccessoriesMasterRepository accessoriesMasterRepository;
    private final YarnMasterRepository yarnMasterRepository;
    private final SubItemMasterRepository subItemMasterRepository;
    private final UnitMasterMapper unitMasterMapper;
    private final AuditService auditService;

    @Transactional
    public UnitMasterResponse create(UnitMasterCreateRequest request) {
        String unitName = normalize(request.unitName());
        validateUniqueUnitName(unitName);

        UnitMaster unit = new UnitMaster();
        unit.setUnitName(unitName);
        unit.setMetersPerUnit(request.metersPerUnit() != null
                ? request.metersPerUnit()
                : knownFactorFor(unitName));

        UnitMaster saved = unitMasterRepository.save(unit);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getUnitName());
        log.info("Unit created: uid={}, unitName={}, metersPerUnit={}", saved.getUid(), saved.getUnitName(),
                saved.getMetersPerUnit());

        return unitMasterMapper.toResponse(saved);
    }

    public UnitMasterResponse getByUid(String uid) {
        UnitMaster unit = findByUid(uid);
        log.info("Unit fetched: uid={}", uid);

        return unitMasterMapper.toResponse(unit);
    }

    public List<UnitMasterResponse> getAll() {
        List<UnitMaster> units = unitMasterRepository.findAll();
        log.info("All units fetched: count={}", units.size());

        return unitMasterMapper.toResponseList(units);
    }

    @Transactional
    public UnitMasterResponse updateByUid(String uid, UnitMasterUpdateRequest request) {
        UnitMaster unit = findByUid(uid);
        List<AuditChange> changes = new ArrayList<>();

        if (request.unitName() != null) {
            String oldName = unit.getUnitName();
            String newName = normalize(request.unitName());
            if (!newName.equals(oldName)) {
                // a rename that only changes case still belongs to this row, so it is not a duplicate
                if (!newName.equalsIgnoreCase(oldName)) {
                    validateUniqueUnitName(newName);
                }
                changes.add(new AuditChange("unitName", oldName, newName));
                unit.setUnitName(newName);
            }
        }
        if (request.metersPerUnit() != null) {
            BigDecimal oldFactor = unit.getMetersPerUnit();
            if (oldFactor == null || oldFactor.compareTo(request.metersPerUnit()) != 0) {
                changes.add(new AuditChange("metersPerUnit", oldFactor, request.metersPerUnit()));
                unit.setMetersPerUnit(request.metersPerUnit());
            }
        }
        if (changes.isEmpty()) {
            return unitMasterMapper.toResponse(unit);
        }

        auditService.recordUpdate(RESOURCE, uid, unit.getUnitName(), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        UnitMaster updated = unitMasterRepository.saveAndFlush(unit);
        log.info("Unit updated: uid={}, unitName={}, changedFields={}", uid, updated.getUnitName(),
                changes.stream().map(AuditChange::getFieldName).toList());

        return unitMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        UnitMaster unit = findByUid(uid);
        if (sizeMasterRepository.existsByUnit(unit)) {
            throw new BadRequestException("Cannot delete unit " + unit.getUnitName() + " because sizes use it");
        }
        if (skuMasterRepository.existsByUnit(unit)) {
            throw new BadRequestException("Cannot delete unit " + unit.getUnitName() + " because SKUs use it");
        }
        if (subItemMasterRepository.existsByUnit(unit)) {
            throw new BadRequestException("Cannot delete unit " + unit.getUnitName()
                    + " because sub items use it");
        }
        if (yarnMasterRepository.existsByUnit(unit)) {
            throw new BadRequestException("Cannot delete unit " + unit.getUnitName()
                    + " because yarns use it");
        }
        if (accessoriesMasterRepository.existsByUnit(unit)) {
            throw new BadRequestException("Cannot delete unit " + unit.getUnitName()
                    + " because accessories use it");
        }

        auditService.recordDelete(RESOURCE, uid, unit.getUnitName());
        unitMasterRepository.delete(unit);
        log.info("Unit deleted: uid={}, unitName={}", uid, unit.getUnitName());
    }

    private UnitMaster findByUid(String uid) {
        return unitMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private void validateUniqueUnitName(String unitName) {
        if (unitMasterRepository.existsByUnitNameIgnoreCase(unitName)) {
            throw new DuplicateResourceException(RESOURCE, "unitName", unitName);
        }
    }

    private static BigDecimal knownFactorFor(String unitName) {
        String factor = KNOWN_METERS_PER_UNIT.get(unitName.toUpperCase(Locale.ROOT).replace(".", ""));
        return factor == null ? null : new BigDecimal(factor);
    }

    // "  sq   cm " -> "sq cm"
    private static String normalize(String unitName) {
        return Objects.requireNonNull(unitName).trim().replaceAll("\\s+", " ");
    }
}
