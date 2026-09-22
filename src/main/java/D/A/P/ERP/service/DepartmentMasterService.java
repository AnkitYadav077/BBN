package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.DepartmentMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.DepartmentMasterMapper;
import D.A.P.ERP.payload.request.DepartmentMasterRequest;
import D.A.P.ERP.payload.response.DepartmentMasterResponse;
import D.A.P.ERP.repo.DepartmentMasterRepository;
import D.A.P.ERP.repo.UserMasterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DepartmentMasterService extends BaseService {

    private static final String RESOURCE = "Department";

    private final DepartmentMasterRepository departmentMasterRepository;
    private final UserMasterRepository userMasterRepository;
    private final AuditService auditService;
    private final DepartmentMasterMapper departmentMasterMapper;

    @Transactional
    public DepartmentMasterResponse create(DepartmentMasterRequest request) {
        String departmentName = normalize(request.departmentName());
        validateUniqueDepartmentName(departmentName);

        DepartmentMaster department = new DepartmentMaster();
        department.setDepartmentName(departmentName);

        DepartmentMaster saved = departmentMasterRepository.save(department);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getDepartmentName());
        log.info("Department created: uid={}, departmentName={}", saved.getUid(), saved.getDepartmentName());

        return departmentMasterMapper.toResponse(saved);
    }

    public List<DepartmentMasterResponse> getAll() {
        List<DepartmentMaster> departments = departmentMasterRepository.findAll();
        log.info("All departments fetched: count={}", departments.size());

        return departmentMasterMapper.toResponseList(departments);
    }

    @Transactional
    public DepartmentMasterResponse updateByUid(String uid, DepartmentMasterRequest request) {
        DepartmentMaster department = findByUid(uid);

        String oldName = department.getDepartmentName();
        String newName = normalize(request.departmentName());
        if (newName.equals(oldName)) {
            return departmentMasterMapper.toResponse(department);
        }
        // a rename that only changes case still belongs to this row, so it is not a duplicate
        if (!newName.equalsIgnoreCase(oldName)) {
            validateUniqueDepartmentName(newName);
        }

        department.setDepartmentName(newName);
        auditService.recordUpdate(RESOURCE, uid, newName,
                List.of(new AuditChange("departmentName", oldName, newName)));

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        DepartmentMaster updated = departmentMasterRepository.saveAndFlush(department);
        log.info("Department updated: uid={}, departmentName {} -> {}", uid, oldName, newName);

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

    private void validateUniqueDepartmentName(String departmentName) {
        if (departmentMasterRepository.existsByDepartmentNameIgnoreCase(departmentName)) {
            throw new DuplicateResourceException(RESOURCE, "departmentName", departmentName);
        }
    }

    // "  cutting   room " -> "cutting room"
    private static String normalize(String departmentName) {
        return departmentName.trim().replaceAll("\s+", " ");
    }
}
