package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.PlantUnitMaster;
import D.A.P.ERP.payload.response.PlantUnitMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in PlantUnitMasterService because the name has to be trimmed first
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface PlantUnitMasterMapper {

    PlantUnitMasterResponse toResponse(PlantUnitMaster plantUnit);

    List<PlantUnitMasterResponse> toResponseList(List<PlantUnitMaster> plantUnits);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
