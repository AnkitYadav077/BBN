package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.PlantUnitMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.PlantUnitMasterMapper;
import D.A.P.ERP.payload.request.PlantUnitMasterRequest;
import D.A.P.ERP.payload.response.PlantUnitMasterResponse;
import D.A.P.ERP.repo.DepartmentMasterRepository;
import D.A.P.ERP.repo.PlantUnitMasterRepository;
import D.A.P.ERP.utils.ChangeTracker;
import D.A.P.ERP.repo.ProductionOrderRepository;
import D.A.P.ERP.repo.PurchaseOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlantUnitMasterService extends BaseService {

    private static final String RESOURCE = "Plant unit";

    private final PlantUnitMasterRepository plantUnitMasterRepository;
    private final DepartmentMasterRepository departmentMasterRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final ProductionOrderRepository productionOrderRepository;
    private final PlantUnitMasterMapper plantUnitMasterMapper;
    private final AuditService auditService;

    @Transactional
    public PlantUnitMasterResponse create(PlantUnitMasterRequest request) {
        String name = normalize(request.plantUnitName());
        validateUniqueName(name);

        PlantUnitMaster plantUnit = new PlantUnitMaster();
        plantUnit.setPlantUnitName(name);
        plantUnit.setAddressLine1(normalizeOrNull(request.addressLine1()));
        plantUnit.setAddressLine2(normalizeOrNull(request.addressLine2()));
        plantUnit.setCity(normalizeOrNull(request.city()));
        plantUnit.setPinCode(normalizeOrNull(request.pinCode()));
        plantUnit.setState(normalizeOrNull(request.state()));

        PlantUnitMaster saved = plantUnitMasterRepository.save(plantUnit);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getPlantUnitName());
        log.info("Plant unit created: uid={}, plantUnitName={}", saved.getUid(), saved.getPlantUnitName());

        return plantUnitMasterMapper.toResponse(saved);
    }

    public PlantUnitMasterResponse getByUid(String uid) {
        PlantUnitMaster plantUnit = findByUid(uid);
        log.info("Plant unit fetched: uid={}", uid);

        return plantUnitMasterMapper.toResponse(plantUnit);
    }

    public List<PlantUnitMasterResponse> getAll() {
        List<PlantUnitMaster> all = plantUnitMasterRepository.findAll();
        log.info("All plant units fetched: count={}", all.size());

        return plantUnitMasterMapper.toResponseList(all);
    }

    @Transactional
    public PlantUnitMasterResponse updateByUid(String uid, PlantUnitMasterRequest request) {
        PlantUnitMaster plantUnit = findByUid(uid);

        List<AuditChange> changes = ChangeTracker.changes(request, plantUnit);
        // the name is trimmed before it is compared, so it is tracked by hand below
        changes.removeIf(change -> "plantUnitName".equals(change.getFieldName()));

        String oldName = plantUnit.getPlantUnitName();
        String newName = normalize(request.plantUnitName());
        if (!newName.equals(oldName)) {
            // a rename that only changes case still belongs to this row, so no duplicate
            if (!newName.equalsIgnoreCase(oldName)) {
                validateUniqueName(newName);
            }
            changes.add(new AuditChange("plantUnitName", oldName, newName));
            plantUnit.setPlantUnitName(newName);
        }

        apply(normalizeOrNull(request.addressLine1()), plantUnit::setAddressLine1);
        apply(normalizeOrNull(request.addressLine2()), plantUnit::setAddressLine2);
        apply(normalizeOrNull(request.city()), plantUnit::setCity);
        apply(normalizeOrNull(request.pinCode()), plantUnit::setPinCode);
        apply(normalizeOrNull(request.state()), plantUnit::setState);

        if (changes.isEmpty()) {
            return plantUnitMasterMapper.toResponse(plantUnit);
        }
        auditService.recordUpdate(RESOURCE, uid, plantUnit.getPlantUnitName(), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        PlantUnitMaster updated = plantUnitMasterRepository.saveAndFlush(plantUnit);
        log.info("Plant unit updated: uid={}, changedFields={}", uid,
                ChangeTracker.fieldNames(changes));

        return plantUnitMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        PlantUnitMaster plantUnit = findByUid(uid);
        if (departmentMasterRepository.existsByPlantUnit(plantUnit)) {
            throw new BadRequestException("Cannot delete plant unit " + plantUnit.getPlantUnitName()
                    + " because departments are in it");
        }
        if (purchaseOrderRepository.existsByDeliverTo(plantUnit)) {
            throw new BadRequestException("Cannot delete plant unit " + plantUnit.getPlantUnitName()
                    + " because purchase orders are delivered to it");
        }
        if (productionOrderRepository.existsByDeliverTo(plantUnit)) {
            throw new BadRequestException("Cannot delete plant unit " + plantUnit.getPlantUnitName()
                    + " because production orders are delivered to it");
        }

        auditService.recordDelete(RESOURCE, uid, plantUnit.getPlantUnitName());
        plantUnitMasterRepository.delete(plantUnit);
        log.info("Plant unit deleted: uid={}, plantUnitName={}", uid, plantUnit.getPlantUnitName());
    }

    private PlantUnitMaster findByUid(String uid) {
        return plantUnitMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    /**
     * Sets a field when the request gave one, and leaves it alone when it did not. Leaving a
     * field out of a PATCH means "do not touch it" rather than "clear it".
     */
    private static void apply(String value, java.util.function.Consumer<String> setter) {
        if (value != null) {
            setter.accept(value);
        }
    }

    // like normalize, but an absent or empty value stays absent rather than becoming ""
    private static String normalizeOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = normalize(value);
        return trimmed.isEmpty() ? null : trimmed;
    }

    private void validateUniqueName(String name) {
        if (plantUnitMasterRepository.existsByPlantUnitNameIgnoreCase(name)) {
            throw new DuplicateResourceException(RESOURCE, "plantUnitName", name);
        }
    }

    // "  unit   1 " -> "unit 1"
    private static String normalize(String name) {
        return name.trim().replaceAll("\s+", " ");
    }
}
