package D.A.P.ERP.repo;

import D.A.P.ERP.entity.DepartmentMaster;
import D.A.P.ERP.entity.RoleMaster;
import D.A.P.ERP.entity.UserMaster;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserMasterRepository extends JpaRepository<UserMaster, Long> {

    // fetch the role, department and creator in the same query: the role is needed for permission
    // checks and responses, the department for responses, and the creator for createdByUid
    @EntityGraph(attributePaths = {"role", "department", "createdBy"})
    Optional<UserMaster> findByUid(String uid);

    @EntityGraph(attributePaths = {"role", "department", "createdBy"})
    Optional<UserMaster> findByLoginId(String loginId);

    @EntityGraph(attributePaths = {"role", "department", "createdBy"})
    @Override
    List<UserMaster> findAll();

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmail(String email);

    boolean existsByLoginId(String loginId);

    boolean existsByPhoneNo(String phoneNo);

    boolean existsByCreatedBy(UserMaster creator);

    boolean existsByRole(RoleMaster role);

    boolean existsByDepartment(DepartmentMaster department);

    boolean existsByRole_RoleName(String roleName);
}
