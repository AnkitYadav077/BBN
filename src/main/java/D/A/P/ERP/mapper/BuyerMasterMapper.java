package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.BuyerMaster;
import D.A.P.ERP.payload.request.BuyerMasterCreateRequest;
import D.A.P.ERP.payload.request.BuyerMasterUpdateRequest;
import D.A.P.ERP.payload.response.BuyerMasterResponse;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BuyerMasterMapper {

    @IgnoreBaseEntityFields
    BuyerMaster toEntity(BuyerMasterCreateRequest request);

    @IgnoreBaseEntityFields
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void updateEntity(BuyerMasterUpdateRequest request, @MappingTarget BuyerMaster buyer);

    BuyerMasterResponse toResponse(BuyerMaster buyer);

    List<BuyerMasterResponse> toResponseList(List<BuyerMaster> buyers);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
