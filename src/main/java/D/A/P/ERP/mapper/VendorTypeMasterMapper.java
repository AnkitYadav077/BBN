package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.VendorTypeMaster;
import D.A.P.ERP.payload.response.VendorTypeMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in VendorTypeMasterService because the name has to be trimmed first
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface VendorTypeMasterMapper {

    VendorTypeMasterResponse toResponse(VendorTypeMaster vendorTypeMaster);

    List<VendorTypeMasterResponse> toResponseList(List<VendorTypeMaster> list);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
