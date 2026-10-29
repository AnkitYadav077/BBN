package D.A.P.ERP.repo;

import D.A.P.ERP.entity.YarnGroupMaster;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface YarnGroupMasterRepository extends JpaRepository<YarnGroupMaster, Long> {

    Optional<YarnGroupMaster> findByUid(String uid);

    boolean existsByGroupNameIgnoreCase(String groupName);
}
