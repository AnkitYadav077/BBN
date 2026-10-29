package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.YarnMaster;
import D.A.P.ERP.payload.response.YarnMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in YarnMasterService: the links are looked up by uid and the text trimmed first
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface YarnMasterMapper {

    @Mapping(target = "colour", source = "colour.colourName")
    @Mapping(target = "colourUid", source = "colour.uid")
    @Mapping(target = "unit", source = "unit.unitName")
    @Mapping(target = "unitUid", source = "unit.uid")
    @Mapping(target = "yarnGroup", source = "yarnGroup.groupName")
    @Mapping(target = "yarnGroupUid", source = "yarnGroup.uid")
    YarnMasterResponse toResponse(YarnMaster entity);

    List<YarnMasterResponse> toResponseList(List<YarnMaster> list);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
