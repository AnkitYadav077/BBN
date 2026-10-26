package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.ShapeMaster;
import D.A.P.ERP.payload.response.ShapeMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in ShapeMasterService because the name has to be trimmed first
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ShapeMasterMapper {

    ShapeMasterResponse toResponse(ShapeMaster shapeMaster);

    List<ShapeMasterResponse> toResponseList(List<ShapeMaster> list);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
