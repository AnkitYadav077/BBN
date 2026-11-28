package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.CustomerMaster;
import D.A.P.ERP.payload.response.CustomerMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in CustomerMasterService because every text field is trimmed first
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface CustomerMasterMapper {

    CustomerMasterResponse toResponse(CustomerMaster customer);

    List<CustomerMasterResponse> toResponseList(List<CustomerMaster> customers);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
