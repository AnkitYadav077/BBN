package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.AuditLog;
import D.A.P.ERP.payload.response.AuditChangeResponse;
import D.A.P.ERP.payload.response.AuditLogResponse;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface AuditLogMapper {

    AuditLogResponse toResponse(AuditLog log);

    List<AuditLogResponse> toResponseList(List<AuditLog> logs);

    @Mapping(target = "field", source = "fieldName")
    AuditChangeResponse toChangeResponse(AuditChange change);
}
