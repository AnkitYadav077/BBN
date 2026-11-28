package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.payload.request.SizeMasterCreateRequest;
import D.A.P.ERP.payload.response.SizeMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface SizeMasterMapper {

    // the unit is looked up by uid, the name trimmed and the status defaulted in the service
    @IgnoreBaseEntityFields
    @Mapping(target = "unit", ignore = true)
    @Mapping(target = "sizeName", ignore = true)
    @Mapping(target = "status", ignore = true)
    SizeMaster toEntity(SizeMasterCreateRequest request);

    @Mapping(target = "unit", source = "unit.unitName")
    @Mapping(target = "unitUid", source = "unit.uid")
    SizeMasterResponse toResponse(SizeMaster size);

    List<SizeMasterResponse> toResponseList(List<SizeMaster> sizes);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
