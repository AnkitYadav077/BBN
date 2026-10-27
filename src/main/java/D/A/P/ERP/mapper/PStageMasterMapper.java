package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.PStageMaster;
import D.A.P.ERP.payload.response.PStageMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in PStageMasterService because the name has to be trimmed first
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface PStageMasterMapper {

    PStageMasterResponse toResponse(PStageMaster pstage);

    List<PStageMasterResponse> toResponseList(List<PStageMaster> pstages);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
