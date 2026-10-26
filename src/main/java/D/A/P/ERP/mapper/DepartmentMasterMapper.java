package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.DepartmentMaster;
import D.A.P.ERP.payload.response.DepartmentMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// department entities are built in DepartmentMasterService because the name has to be trimmed first
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface DepartmentMasterMapper {

    @Mapping(target = "plantUnit", source = "plantUnit.plantUnitName")
    @Mapping(target = "plantUnitUid", source = "plantUnit.uid")
    @Mapping(target = "head", source = "head.username")
    @Mapping(target = "headUid", source = "head.uid")
    DepartmentMasterResponse toResponse(DepartmentMaster department);

    List<DepartmentMasterResponse> toResponseList(List<DepartmentMaster> departments);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
