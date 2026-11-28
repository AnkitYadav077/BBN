package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.payload.response.UnitMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in UnitMasterService because the name and code have to be cleaned first
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UnitMasterMapper {

    UnitMasterResponse toResponse(UnitMaster unit);

    List<UnitMasterResponse> toResponseList(List<UnitMaster> units);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
