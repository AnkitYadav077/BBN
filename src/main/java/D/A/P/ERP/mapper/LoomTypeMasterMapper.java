package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.LoomTypeMaster;
import D.A.P.ERP.payload.response.LoomTypeMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in LoomTypeMasterService because the name has to be trimmed first
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface LoomTypeMasterMapper {

    LoomTypeMasterResponse toResponse(LoomTypeMaster loomTypeMaster);

    List<LoomTypeMasterResponse> toResponseList(List<LoomTypeMaster> list);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
