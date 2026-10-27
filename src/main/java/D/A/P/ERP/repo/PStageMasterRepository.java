package D.A.P.ERP.repo;

import D.A.P.ERP.entity.PStageMaster;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PStageMasterRepository extends JpaRepository<PStageMaster, Long> {

    Optional<PStageMaster> findByUid(String uid);

    boolean existsByPstageNameIgnoreCase(String pstageName);
}
