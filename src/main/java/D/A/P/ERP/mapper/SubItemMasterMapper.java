package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.SubItemMaster;
import D.A.P.ERP.payload.response.SubItemMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in SubItemMasterService: the links are looked up by uid and the text trimmed first
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface SubItemMasterMapper {

    @Mapping(target = "colour", source = "colour.colourName")
    @Mapping(target = "colourUid", source = "colour.uid")
    @Mapping(target = "size", source = "size.sizeName")
    @Mapping(target = "sizeUid", source = "size.uid")
    @Mapping(target = "materialType", source = "materialType.materialTypeName")
    @Mapping(target = "materialTypeUid", source = "materialType.uid")
    @Mapping(target = "unit", source = "unit.unitName")
    @Mapping(target = "unitUid", source = "unit.uid")
    SubItemMasterResponse toResponse(SubItemMaster entity);

    List<SubItemMasterResponse> toResponseList(List<SubItemMaster> list);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
