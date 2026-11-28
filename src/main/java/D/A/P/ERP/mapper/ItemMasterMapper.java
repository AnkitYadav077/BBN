package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.ItemMaster;
import D.A.P.ERP.payload.response.ItemMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in ItemMasterService: the name is trimmed and every link looked up by uid
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ItemMasterMapper {

    @Mapping(target = "itemType", source = "itemType.itemTypeName")
    @Mapping(target = "itemTypeUid", source = "itemType.uid")
    @Mapping(target = "unit", source = "unit.unitName")
    @Mapping(target = "unitUid", source = "unit.uid")
    @Mapping(target = "quality", source = "quality.qualityName")
    @Mapping(target = "qualityUid", source = "quality.uid")
    @Mapping(target = "size", source = "size.sizeName")
    @Mapping(target = "sizeUid", source = "size.uid")
    @Mapping(target = "color", source = "color.colorName")
    @Mapping(target = "colorUid", source = "color.uid")
    ItemMasterResponse toResponse(ItemMaster item);

    List<ItemMasterResponse> toResponseList(List<ItemMaster> items);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
