package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.VendorMaster;
import D.A.P.ERP.payload.response.VendorMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in VendorMasterService: the type is looked up by uid and text is trimmed
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface VendorMasterMapper {

    @Mapping(target = "vendorType", source = "vendorType.vendorTypeName")
    @Mapping(target = "vendorTypeUid", source = "vendorType.uid")
    VendorMasterResponse toResponse(VendorMaster vendorMaster);

    List<VendorMasterResponse> toResponseList(List<VendorMaster> list);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
