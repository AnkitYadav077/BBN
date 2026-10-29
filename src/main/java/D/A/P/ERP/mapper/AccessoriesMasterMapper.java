package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.AccessoriesMaster;
import D.A.P.ERP.payload.response.AccessoriesMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in AccessoriesMasterService: the links are looked up by uid and the text trimmed first
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface AccessoriesMasterMapper {

    @Mapping(target = "size", source = "size.sizeName")
    @Mapping(target = "sizeUid", source = "size.uid")
    @Mapping(target = "quality", source = "quality.qualityName")
    @Mapping(target = "qualityUid", source = "quality.uid")
    @Mapping(target = "unit", source = "unit.unitName")
    @Mapping(target = "unitUid", source = "unit.uid")
    AccessoriesMasterResponse toResponse(AccessoriesMaster entity);

    List<AccessoriesMasterResponse> toResponseList(List<AccessoriesMaster> list);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
