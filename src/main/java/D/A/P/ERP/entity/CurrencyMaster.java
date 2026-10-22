package D.A.P.ERP.entity;

import D.A.P.ERP.entity.core.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "currency_master")
@Getter
@Setter
@NoArgsConstructor
public class CurrencyMaster extends BaseEntity {

    // ISO 4217 code, always stored in upper case, e.g. USD
    @Column(nullable = false, unique = true, length = 3)
    private String currencyCode;

    // the readable name shown next to the code, e.g. US Dollar
    @Column(length = 50)
    private String currencyName;
}
