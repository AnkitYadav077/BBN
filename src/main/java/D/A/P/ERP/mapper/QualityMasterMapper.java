package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.QualityMaster;
import D.A.P.ERP.payload.response.QualityMasterResponse;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in QualityMasterService because the name has to be trimmed first
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface QualityMasterMapper {

    QualityMasterResponse toResponse(QualityMaster quality);

    List<QualityMasterResponse> toResponseList(List<QualityMaster> qualitys);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
