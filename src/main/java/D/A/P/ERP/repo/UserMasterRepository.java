package D.A.P.ERP.repo;

import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.enums.Role;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserMasterRepository extends JpaRepository<UserMaster, Long> {

    // fetch the admin in the same query so mapping createdByAdminUid does not trigger extra queries
    @EntityGraph(attributePaths = "createdByAdmin")
    Optional<UserMaster> findByUid(String uid);

    @EntityGraph(attributePaths = "createdByAdmin")
    Optional<UserMaster> findByLoginId(String loginId);

    @EntityGraph(attributePaths = "createdByAdmin")
    @Override
    List<UserMaster> findAll();

    boolean existsByEmail(String email);

    boolean existsByLoginId(String loginId);

    boolean existsByPhoneNo(String phoneNo);

    boolean existsByCreatedByAdmin(UserMaster admin);

    boolean existsByRole(Role role);
}
