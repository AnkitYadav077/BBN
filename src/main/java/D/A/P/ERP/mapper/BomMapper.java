package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.Bom;
import D.A.P.ERP.entity.BomAccessory;
import D.A.P.ERP.entity.BomSubItem;
import D.A.P.ERP.entity.BomYarn;
import D.A.P.ERP.entity.SkuImage;
import D.A.P.ERP.payload.response.BomAccessoryResponse;
import D.A.P.ERP.payload.response.BomResponse;
import D.A.P.ERP.payload.response.BomSubItemResponse;
import D.A.P.ERP.payload.response.BomYarnResponse;
import D.A.P.ERP.utils.SkuImageUrl;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.Named;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in BomService: every link is looked up by uid first
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BomMapper {

    @Mapping(target = "sku", source = "sku.itemCode")
    @Mapping(target = "skuUid", source = "sku.uid")
    @Mapping(target = "styleName", source = "sku.styleName")
    @Mapping(target = "imagePath", source = "sku.image.imagePath")
    @Mapping(target = "imageUrl", source = "sku.image", qualifiedByName = "skuImageUrl")
    BomResponse toResponse(Bom bom);

    List<BomResponse> toResponseList(List<Bom> boms);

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
    BomYarnResponse toYarnResponse(BomYarn line);

    List<BomYarnResponse> toYarnResponseList(List<BomYarn> lines);

    @Mapping(target = "subItem", source = "subItem.itemName")
    @Mapping(target = "subItemUid", source = "subItem.uid")
    @Mapping(target = "unit", source = "unit.unitName")
    @Mapping(target = "unitUid", source = "unit.uid")
    @Mapping(target = "pstage", source = "pstage.pstageName")
    @Mapping(target = "pstageUid", source = "pstage.uid")
    BomSubItemResponse toSubItemResponse(BomSubItem line);

    List<BomSubItemResponse> toSubItemResponseList(List<BomSubItem> lines);

    @Mapping(target = "accessories", source = "accessories.accessoriesName")
    @Mapping(target = "accessoriesUid", source = "accessories.uid")
    @Mapping(target = "unit", source = "unit.unitName")
    @Mapping(target = "unitUid", source = "unit.uid")
    @Mapping(target = "pstage", source = "pstage.pstageName")
    @Mapping(target = "pstageUid", source = "pstage.uid")
    BomAccessoryResponse toAccessoryResponse(BomAccessory line);

    List<BomAccessoryResponse> toAccessoryResponseList(List<BomAccessory> lines);

    /**
     * The download URL of the SKU's image, or null when it has none.
     */
    @Named("skuImageUrl")
    default String skuImageUrl(SkuImage image) {
        return image == null || image.getSku() == null ? null : SkuImageUrl.of(image.getSku().getUid());
    }

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
