package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.Stock;
import D.A.P.ERP.payload.response.StockResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in StockService: the item is looked up by uid and the figures worked out there
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface StockMapper {

    @Mapping(target = "item", source = "item.itemName")
    @Mapping(target = "itemUid", source = "item.uid")
    @Mapping(target = "itemStatus", source = "item.status")
    @Mapping(target = "itemType", source = "item.itemType.itemTypeName")
    @Mapping(target = "itemTypeUid", source = "item.itemType.uid")
    @Mapping(target = "size", source = "item.size.sizeName")
    @Mapping(target = "sizeUid", source = "item.size.uid")
    @Mapping(target = "quality", source = "item.quality.qualityName")
    @Mapping(target = "qualityUid", source = "item.quality.uid")
    @Mapping(target = "color", source = "item.color.colorName")
    @Mapping(target = "colorUid", source = "item.color.uid")
    @Mapping(target = "unitCode", source = "item.unit.code")
    @Mapping(target = "unit", source = "item.unit.unitName")
    @Mapping(target = "unitUid", source = "item.unit.uid")
    @Mapping(target = "edited", expression = "java(stock.getTotalQtyEditedAt() != null)")
    @Mapping(target = "lastUpdated",
            expression = "java(stock.getLastModifiedDate().orElse(stock.getCreatedDate().orElse(null)))")
    StockResponse toResponse(Stock stock);

    List<StockResponse> toResponseList(List<Stock> stocks);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
