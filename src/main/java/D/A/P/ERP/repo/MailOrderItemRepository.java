package D.A.P.ERP.repo;

import D.A.P.ERP.entity.MailOrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MailOrderItemRepository extends JpaRepository<MailOrderItem, Long> {

    Optional<MailOrderItem> findByUid(String uid);
}
