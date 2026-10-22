package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.CurrencyMaster;
import D.A.P.ERP.payload.response.CurrencyMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// currency entities are built in CurrencyMasterService because the code has to be normalised first
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface CurrencyMasterMapper {

    CurrencyMasterResponse toResponse(CurrencyMaster currency);

    List<CurrencyMasterResponse> toResponseList(List<CurrencyMaster> currencies);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
