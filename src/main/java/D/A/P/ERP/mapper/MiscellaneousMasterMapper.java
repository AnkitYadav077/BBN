package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.MiscellaneousMaster;
import D.A.P.ERP.payload.response.MiscellaneousMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in MiscellaneousMasterService: the links are looked up by uid and the text trimmed first
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface MiscellaneousMasterMapper {

    @Mapping(target = "size", source = "size.sizeName")
    @Mapping(target = "sizeUid", source = "size.uid")
    @Mapping(target = "colour", source = "colour.colourName")
    @Mapping(target = "colourUid", source = "colour.uid")
    MiscellaneousMasterResponse toResponse(MiscellaneousMaster entity);

    List<MiscellaneousMasterResponse> toResponseList(List<MiscellaneousMaster> list);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
