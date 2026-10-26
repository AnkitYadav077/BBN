package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.payload.response.ColourMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in ColourMasterService because the name has to be trimmed first
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ColourMasterMapper {

    ColourMasterResponse toResponse(ColourMaster colourMaster);

    List<ColourMasterResponse> toResponseList(List<ColourMaster> list);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
