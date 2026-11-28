package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.ColorMaster;
import D.A.P.ERP.payload.response.ColorMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in ColorMasterService because the name has to be trimmed first
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ColorMasterMapper {

    ColorMasterResponse toResponse(ColorMaster color);

    List<ColorMasterResponse> toResponseList(List<ColorMaster> colors);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
