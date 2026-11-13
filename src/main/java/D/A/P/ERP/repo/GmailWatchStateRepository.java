package D.A.P.ERP.repo;

import D.A.P.ERP.entity.GmailWatchState;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface GmailWatchStateRepository extends JpaRepository<GmailWatchState, Long> {

    Optional<GmailWatchState> findByEmailAddress(String emailAddress);
}
