package D.A.P.ERP.repo;

import D.A.P.ERP.entity.DepartmentMaster;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DepartmentMasterRepository extends JpaRepository<DepartmentMaster, Long> {

    Optional<DepartmentMaster> findByUid(String uid);

    boolean existsByDepartmentNameIgnoreCase(String departmentName);
}
