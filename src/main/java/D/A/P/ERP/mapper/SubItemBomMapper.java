package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.SubItemBom;
import D.A.P.ERP.entity.SubItemBomSubItem;
import D.A.P.ERP.entity.SubItemBomYarn;
import D.A.P.ERP.payload.response.BomSubItemResponse;
import D.A.P.ERP.payload.response.BomYarnResponse;
import D.A.P.ERP.payload.response.SubItemBomResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in SubItemBomService: every link is looked up by uid first
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface SubItemBomMapper {

    @Mapping(target = "subItem", source = "subItem.itemName")
    @Mapping(target = "subItemUid", source = "subItem.uid")
    @Mapping(target = "colour", source = "subItem.colour.colourName")
    @Mapping(target = "size", source = "subItem.size.sizeName")
    @Mapping(target = "materialType", source = "subItem.materialType.materialTypeName")
    @Mapping(target = "unit", source = "subItem.unit.unitName")
    SubItemBomResponse toResponse(SubItemBom bom);

    List<SubItemBomResponse> toResponseList(List<SubItemBom> boms);

    // the line responses are shared with a SKU's BOM: the same fields, asked one level down
    @Mapping(target = "yarn", source = "yarn.yarnName")
    @Mapping(target = "yarnUid", source = "yarn.uid")
    @Mapping(target = "yarnCode", source = "yarn.code")
    @Mapping(target = "unit", source = "unit.unitName")
    @Mapping(target = "unitUid", source = "unit.uid")
    @Mapping(target = "pstage", source = "pstage.pstageName")
    @Mapping(target = "pstageUid", source = "pstage.uid")
    @Mapping(target = "colour", source = "colour.colourName")
    @Mapping(target = "colourUid", source = "colour.uid")
    // the entity calls these dyeing and coning; the API keeps the is- prefix the request uses
    @Mapping(target = "isDyeing", source = "dyeing")
    @Mapping(target = "isConing", source = "coning")
    BomYarnResponse toYarnResponse(SubItemBomYarn line);

    List<BomYarnResponse> toYarnResponseList(List<SubItemBomYarn> lines);

    @Mapping(target = "subItem", source = "subItem.itemName")
    @Mapping(target = "subItemUid", source = "subItem.uid")
    @Mapping(target = "unit", source = "unit.unitName")
    @Mapping(target = "unitUid", source = "unit.uid")
    @Mapping(target = "pstage", source = "pstage.pstageName")
    @Mapping(target = "pstageUid", source = "pstage.uid")
    BomSubItemResponse toSubItemResponse(SubItemBomSubItem line);

    List<BomSubItemResponse> toSubItemResponseList(List<SubItemBomSubItem> lines);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
