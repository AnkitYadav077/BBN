package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.payload.response.SizeMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// size entities are built in SizeMasterService, which also works out the name and the areas
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface SizeMasterMapper {

    @Mapping(target = "unit", source = "unit.unitName")
    @Mapping(target = "unitUid", source = "unit.uid")
    SizeMasterResponse toResponse(SizeMaster size);

    List<SizeMasterResponse> toResponseList(List<SizeMaster> sizes);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
