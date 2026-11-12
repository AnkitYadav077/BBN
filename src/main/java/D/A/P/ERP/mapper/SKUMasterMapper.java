package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.SkuImage;
import D.A.P.ERP.entity.SkuPstage;
import D.A.P.ERP.payload.request.SKUMasterCreateRequest;
import D.A.P.ERP.payload.request.SKUMasterUpdateRequest;
import D.A.P.ERP.payload.response.SKUMasterResponse;
import D.A.P.ERP.payload.response.SkuPstageResponse;
import D.A.P.ERP.utils.SkuImageUrl;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.MappingTarget;
import org.mapstruct.Named;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface SKUMasterMapper {

    // every link is looked up by uid in the service, and so is status
    @IgnoreBaseEntityFields
    @Mapping(target = "materialType", ignore = true)
    @Mapping(target = "buyer", ignore = true)
    @Mapping(target = "size", ignore = true)
    @Mapping(target = "colour", ignore = true)
    @Mapping(target = "loomType", ignore = true)
    @Mapping(target = "shape", ignore = true)
    @Mapping(target = "unit", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "pstages", ignore = true)
    @Mapping(target = "image", ignore = true)
    SKUMaster toEntity(SKUMasterCreateRequest request);

    @IgnoreBaseEntityFields
    @Mapping(target = "materialType", ignore = true)
    @Mapping(target = "buyer", ignore = true)
    @Mapping(target = "size", ignore = true)
    @Mapping(target = "colour", ignore = true)
    @Mapping(target = "loomType", ignore = true)
    @Mapping(target = "shape", ignore = true)
    @Mapping(target = "unit", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "pstages", ignore = true)
    @Mapping(target = "image", ignore = true)
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void updateEntity(SKUMasterUpdateRequest request, @MappingTarget SKUMaster sku);

    @Mapping(target = "materialType", source = "materialType.materialTypeName")
    @Mapping(target = "materialTypeUid", source = "materialType.uid")
    @Mapping(target = "buyer", source = "buyer.buyerName")
    @Mapping(target = "buyerUid", source = "buyer.uid")
    @Mapping(target = "size", source = "size.sizeName")
    @Mapping(target = "sizeUid", source = "size.uid")
    @Mapping(target = "colour", source = "colour.colourName")
    @Mapping(target = "colourUid", source = "colour.uid")
    @Mapping(target = "loomType", source = "loomType.loomTypeName")
    @Mapping(target = "loomTypeUid", source = "loomType.uid")
    @Mapping(target = "shape", source = "shape.shapeName")
    @Mapping(target = "shapeUid", source = "shape.uid")
    @Mapping(target = "unit", source = "unit.unitName")
    @Mapping(target = "unitUid", source = "unit.uid")
    @Mapping(target = "imagePath", source = "image.imagePath")
    @Mapping(target = "imageUrl", source = "image", qualifiedByName = "skuImageUrl")
    SKUMasterResponse toResponse(SKUMaster sku);

    List<SKUMasterResponse> toResponseList(List<SKUMaster> skus);

    @Mapping(target = "pstage", source = "pstage.pstageName")
    @Mapping(target = "pstageUid", source = "pstage.uid")
    SkuPstageResponse toPstageResponse(SkuPstage stage);

    List<SkuPstageResponse> toPstageResponseList(List<SkuPstage> stages);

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
