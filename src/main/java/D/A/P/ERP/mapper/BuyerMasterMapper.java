package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.BuyerMaster;
import D.A.P.ERP.payload.request.BuyerMasterCreateRequest;
import D.A.P.ERP.payload.request.BuyerMasterUpdateRequest;
import D.A.P.ERP.payload.response.BuyerMasterResponse;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BuyerMasterMapper {

    // the currency is looked up by uid in the service
    @IgnoreBaseEntityFields
    @Mapping(target = "currency", ignore = true)
    BuyerMaster toEntity(BuyerMasterCreateRequest request);

    @IgnoreBaseEntityFields
    @Mapping(target = "currency", ignore = true)
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void updateEntity(BuyerMasterUpdateRequest request, @MappingTarget BuyerMaster buyer);

    @Mapping(target = "currency", source = "currency.currencyCode")
    @Mapping(target = "currencyUid", source = "currency.uid")
    BuyerMasterResponse toResponse(BuyerMaster buyer);

    List<BuyerMasterResponse> toResponseList(List<BuyerMaster> buyers);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
