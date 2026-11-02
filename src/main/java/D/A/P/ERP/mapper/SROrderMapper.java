package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.OrderedItem;
import D.A.P.ERP.entity.SROrder;
import D.A.P.ERP.entity.SkuImage;
import D.A.P.ERP.payload.request.SROrderCreateRequest;
import D.A.P.ERP.payload.request.SROrderUpdateRequest;
import D.A.P.ERP.payload.response.OrderedItemResponse;
import D.A.P.ERP.payload.response.SROrderResponse;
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
public interface SROrderMapper {

    // the buyer, the currency and the three users are looked up by uid in the service
    @IgnoreBaseEntityFields
    @Mapping(target = "ion", ignore = true)
    @Mapping(target = "approved", ignore = true)
    // approving is what fills these; see SROrderService#approve
    @Mapping(target = "everApproved", ignore = true)
    @Mapping(target = "approvedItems", ignore = true)
    @Mapping(target = "buyer", ignore = true)
    @Mapping(target = "currency", ignore = true)
    @Mapping(target = "merchandiser", ignore = true)
    @Mapping(target = "marketingHead", ignore = true)
    @Mapping(target = "productHead", ignore = true)
    @Mapping(target = "items", ignore = true)
    SROrder toEntity(SROrderCreateRequest request);

    @IgnoreBaseEntityFields
    @Mapping(target = "ion", ignore = true)
    @Mapping(target = "approved", ignore = true)
    // approving is what fills these; see SROrderService#approve
    @Mapping(target = "everApproved", ignore = true)
    @Mapping(target = "approvedItems", ignore = true)
    @Mapping(target = "buyer", ignore = true)
    @Mapping(target = "currency", ignore = true)
    @Mapping(target = "merchandiser", ignore = true)
    @Mapping(target = "marketingHead", ignore = true)
    @Mapping(target = "productHead", ignore = true)
    @Mapping(target = "items", ignore = true)
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void updateEntity(SROrderUpdateRequest request, @MappingTarget SROrder order);

    @Mapping(target = "ion", source = "ion", qualifiedByName = "prefixedIon")
    @Mapping(target = "isApprove", source = "approved")
    @Mapping(target = "buyer", source = "buyer.buyerName")
    @Mapping(target = "buyerUid", source = "buyer.uid")
    @Mapping(target = "currency", source = "currency.currencyCode")
    @Mapping(target = "currencyUid", source = "currency.uid")
    @Mapping(target = "merchandiser", source = "merchandiser.username")
    @Mapping(target = "merchandiserUid", source = "merchandiser.uid")
    @Mapping(target = "marketingHead", source = "marketingHead.username")
    @Mapping(target = "marketingHeadUid", source = "marketingHead.uid")
    @Mapping(target = "productHead", source = "productHead.username")
    @Mapping(target = "productHeadUid", source = "productHead.uid")
    SROrderResponse toResponse(SROrder order);

    List<SROrderResponse> toResponseList(List<SROrder> orders);

    @Mapping(target = "sku", source = "sku.itemCode")
    @Mapping(target = "skuUid", source = "sku.uid")
    @Mapping(target = "styleName", source = "sku.styleName")
    @Mapping(target = "imagePath", source = "sku.image.imagePath")
    @Mapping(target = "imageUrl", source = "sku.image", qualifiedByName = "skuImageUrl")
    @Mapping(target = "prodHead", source = "prodHead.username")
    @Mapping(target = "prodHeadUid", source = "prodHead.uid")
    OrderedItemResponse toItemResponse(OrderedItem item);

    List<OrderedItemResponse> toItemResponseList(List<OrderedItem> items);

    @Named("prefixedIon")
    default String prefixedIon(Long ion) {
        return ion == null ? null : SROrder.ION_PREFIX + ion;
    }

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
