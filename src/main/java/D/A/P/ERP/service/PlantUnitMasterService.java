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
    private final PlantUnitMasterMapper plantUnitMasterMapper;
    private final AuditService auditService;

    @Transactional
    public PlantUnitMasterResponse create(PlantUnitMasterRequest request) {
        String name = normalize(request.plantUnitName());
        validateUniqueName(name);

        PlantUnitMaster plantUnit = new PlantUnitMaster();
        plantUnit.setPlantUnitName(name);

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

        String oldName = plantUnit.getPlantUnitName();
        String newName = normalize(request.plantUnitName());
        if (newName.equals(oldName)) {
            return plantUnitMasterMapper.toResponse(plantUnit);
        }
        // a rename that only changes case still belongs to this row, so it is not a duplicate
        if (!newName.equalsIgnoreCase(oldName)) {
            validateUniqueName(newName);
        }

        plantUnit.setPlantUnitName(newName);
        auditService.recordUpdate(RESOURCE, uid, newName, List.of(new AuditChange("plantUnitName", oldName, newName)));

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        PlantUnitMaster updated = plantUnitMasterRepository.saveAndFlush(plantUnit);
        log.info("Plant unit updated: uid={}, plantUnitName {} -> {}", uid, oldName, newName);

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

        auditService.recordDelete(RESOURCE, uid, plantUnit.getPlantUnitName());
        plantUnitMasterRepository.delete(plantUnit);
        log.info("Plant unit deleted: uid={}, plantUnitName={}", uid, plantUnit.getPlantUnitName());
    }

    private PlantUnitMaster findByUid(String uid) {
        return plantUnitMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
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
