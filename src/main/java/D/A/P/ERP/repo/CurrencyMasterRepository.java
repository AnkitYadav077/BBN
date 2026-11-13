package D.A.P.ERP.repo;

import D.A.P.ERP.entity.CurrencyMaster;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CurrencyMasterRepository extends JpaRepository<CurrencyMaster, Long> {

    Optional<CurrencyMaster> findByUid(String uid);

    boolean existsByCurrencyCode(String currencyCode);

    boolean existsByCurrencyNameIgnoreCase(String currencyName);

    // an order writes its currency either way - "USD" or "US Dollar" - so both are tried
    Optional<CurrencyMaster> findByCurrencyCodeIgnoreCase(String currencyCode);

    Optional<CurrencyMaster> findByCurrencyNameIgnoreCase(String currencyName);
}
