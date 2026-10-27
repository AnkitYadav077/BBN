package D.A.P.ERP.repo;

import D.A.P.ERP.entity.PStageMaster;
import D.A.P.ERP.entity.SkuPstage;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SkuPstageRepository extends JpaRepository<SkuPstage, Long> {

    boolean existsByPstage(PStageMaster pstage);
}
