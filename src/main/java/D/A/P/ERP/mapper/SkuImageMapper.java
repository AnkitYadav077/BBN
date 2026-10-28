package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.SkuImage;
import D.A.P.ERP.payload.response.SkuImageResponse;
import D.A.P.ERP.utils.SkuImageUrl;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.Named;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.Optional;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface SkuImageMapper {

    @Mapping(target = "skuUid", source = "sku.uid")
    @Mapping(target = "itemCode", source = "sku.itemCode")
    @Mapping(target = "imageUrl", source = "sku.uid", qualifiedByName = "imageUrl")
    SkuImageResponse toResponse(SkuImage image);

    @Named("imageUrl")
    default String imageUrl(String skuUid) {
        return SkuImageUrl.of(skuUid);
    }

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
