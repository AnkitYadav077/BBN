package D.A.P.ERP.repo;

import D.A.P.ERP.entity.MailOrderAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MailOrderAttachmentRepository extends JpaRepository<MailOrderAttachment, Long> {

    Optional<MailOrderAttachment> findByUid(String uid);
}
