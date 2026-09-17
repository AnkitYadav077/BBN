package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.RoleMaster;
import D.A.P.ERP.payload.response.RoleMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// role entities are built in RoleMasterService because the name has to be normalised first
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface RoleMasterMapper {

    RoleMasterResponse toResponse(RoleMaster role);

    List<RoleMasterResponse> toResponseList(List<RoleMaster> roles);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
