package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.MaterialTypeMaster;
import D.A.P.ERP.payload.response.MaterialTypeMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in MaterialTypeMasterService because the name has to be trimmed first
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface MaterialTypeMasterMapper {

    MaterialTypeMasterResponse toResponse(MaterialTypeMaster materialTypeMaster);

    List<MaterialTypeMasterResponse> toResponseList(List<MaterialTypeMaster> list);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
