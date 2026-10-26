package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.DepartmentMaster;
import D.A.P.ERP.entity.PlantUnitMaster;
import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.DepartmentMasterMapper;
import D.A.P.ERP.payload.request.DepartmentMasterCreateRequest;
import D.A.P.ERP.payload.request.DepartmentMasterUpdateRequest;
import D.A.P.ERP.payload.response.DepartmentMasterResponse;
import D.A.P.ERP.repo.DepartmentMasterRepository;
import D.A.P.ERP.repo.PlantUnitMasterRepository;
import D.A.P.ERP.repo.UserMasterRepository;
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
public class DepartmentMasterService extends BaseService {

    private static final String RESOURCE = "Department";

    private final DepartmentMasterRepository departmentMasterRepository;
    private final PlantUnitMasterRepository plantUnitMasterRepository;
    private final UserMasterRepository userMasterRepository;
    private final DepartmentMasterMapper departmentMasterMapper;
    private final AuditService auditService;

    @Transactional
    public DepartmentMasterResponse create(DepartmentMasterCreateRequest request) {
        String departmentName = normalize(request.departmentName());
        validateUniqueDepartmentName(departmentName);

        DepartmentMaster department = new DepartmentMaster();
        department.setDepartmentName(departmentName);
        department.setPlantUnit(request.plantUnitUid() == null ? null : findPlantUnit(request.plantUnitUid()));
        department.setHead(request.headUid() == null ? null : findUser(request.headUid()));

        DepartmentMaster saved = departmentMasterRepository.save(department);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getDepartmentName());
        log.info("Department created: uid={}, departmentName={}", saved.getUid(), saved.getDepartmentName());

        return departmentMasterMapper.toResponse(saved);
    }

    public DepartmentMasterResponse getByUid(String uid) {
        DepartmentMaster department = findByUid(uid);
        log.info("Department fetched: uid={}", uid);

        return departmentMasterMapper.toResponse(department);
    }

    public List<DepartmentMasterResponse> getAll() {
        List<DepartmentMaster> departments = departmentMasterRepository.findAll();
        log.info("All departments fetched: count={}", departments.size());

        return departmentMasterMapper.toResponseList(departments);
    }

    @Transactional
    public DepartmentMasterResponse updateByUid(String uid, DepartmentMasterUpdateRequest request) {
        DepartmentMaster department = findByUid(uid);
        List<AuditChange> changes = new ArrayList<>();

        if (request.departmentName() != null) {
            String oldName = department.getDepartmentName();
            String newName = normalize(request.departmentName());
            if (!newName.equals(oldName)) {
                // a rename that only changes case still belongs to this row, so it is not a duplicate
                if (!newName.equalsIgnoreCase(oldName)) {
                    validateUniqueDepartmentName(newName);
                }
                changes.add(new AuditChange("departmentName", oldName, newName));
                department.setDepartmentName(newName);
            }
        }
        String currentPlantUnitUid = department.getPlantUnit() != null ? department.getPlantUnit().getUid() : null;
        if (request.plantUnitUid() != null && !request.plantUnitUid().equals(currentPlantUnitUid)) {
            PlantUnitMaster newPlantUnit = findPlantUnit(request.plantUnitUid());
            changes.add(new AuditChange("plantUnit",
                    department.getPlantUnit() != null ? department.getPlantUnit().getPlantUnitName() : null,
                    newPlantUnit.getPlantUnitName()));
            department.setPlantUnit(newPlantUnit);
        }
        String currentHeadUid = department.getHead() != null ? department.getHead().getUid() : null;
        if (request.headUid() != null && !request.headUid().equals(currentHeadUid)) {
            UserMaster newHead = findUser(request.headUid());
            changes.add(new AuditChange("head",
                    department.getHead() != null ? department.getHead().getUsername() : null,
                    newHead.getUsername()));
            department.setHead(newHead);
        }
        if (changes.isEmpty()) {
            return departmentMasterMapper.toResponse(department);
        }

        auditService.recordUpdate(RESOURCE, uid, department.getDepartmentName(), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        DepartmentMaster updated = departmentMasterRepository.saveAndFlush(department);
        log.info("Department updated: uid={}, departmentName={}, changedFields={}", uid,
                updated.getDepartmentName(), changes.stream().map(AuditChange::getFieldName).toList());

        return departmentMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        DepartmentMaster department = findByUid(uid);
        if (userMasterRepository.existsByDepartment(department)) {
            throw new BadRequestException("Cannot delete department " + department.getDepartmentName()
                    + " because users are in this department");
        }

        auditService.recordDelete(RESOURCE, uid, department.getDepartmentName());
        departmentMasterRepository.delete(department);
        log.info("Department deleted: uid={}, departmentName={}", uid, department.getDepartmentName());
    }

    private DepartmentMaster findByUid(String uid) {
        return departmentMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private PlantUnitMaster findPlantUnit(String plantUnitUid) {
        return plantUnitMasterRepository.findByUid(plantUnitUid)
                .orElseThrow(() -> new ResourceNotFoundException("Plant unit", "uid", plantUnitUid));
    }

    private UserMaster findUser(String userUid) {
        return userMasterRepository.findByUid(userUid)
                .orElseThrow(() -> new ResourceNotFoundException("User", "uid", userUid));
    }

    private void validateUniqueDepartmentName(String departmentName) {
        if (departmentMasterRepository.existsByDepartmentNameIgnoreCase(departmentName)) {
            throw new DuplicateResourceException(RESOURCE, "departmentName", departmentName);
        }
    }

    // "  cutting   room " -> "cutting room"
    private static String normalize(String departmentName) {
        return departmentName.trim().replaceAll("\\s+", " ");
    }
}
