package D.A.P.ERP.repo;

import D.A.P.ERP.entity.RoleMaster;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RoleMasterRepository extends JpaRepository<RoleMaster, Long> {

    Optional<RoleMaster> findByUid(String uid);

    Optional<RoleMaster> findByRoleName(String roleName);

    boolean existsByRoleName(String roleName);
}
