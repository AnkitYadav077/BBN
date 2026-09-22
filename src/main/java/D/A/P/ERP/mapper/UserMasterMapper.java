package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.payload.request.SuperAdminCreateRequest;
import D.A.P.ERP.payload.request.UserMasterCreateRequest;
import D.A.P.ERP.payload.request.UserMasterUpdateRequest;
import D.A.P.ERP.payload.response.UserMasterResponse;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UserMasterMapper {

    // role, department and passwordHash are set by the service; createdBy is filled by BaseEntity
    @IgnoreBaseEntityFields
    @Mapping(target = "role", ignore = true)
    @Mapping(target = "department", ignore = true)
    @Mapping(target = "passwordHash", ignore = true)
    @Mapping(target = "passwordChangedAt", ignore = true)
    UserMaster toEntity(UserMasterCreateRequest request);

    @IgnoreBaseEntityFields
    @Mapping(target = "role", ignore = true)
    @Mapping(target = "department", ignore = true)
    @Mapping(target = "passwordHash", ignore = true)
    @Mapping(target = "passwordChangedAt", ignore = true)
    UserMaster toEntity(SuperAdminCreateRequest request);

    // login id and password have their own APIs; role and department are checked and set by the service
    @IgnoreBaseEntityFields
    @Mapping(target = "role", ignore = true)
    @Mapping(target = "department", ignore = true)
    @Mapping(target = "loginId", ignore = true)
    @Mapping(target = "passwordHash", ignore = true)
    @Mapping(target = "passwordChangedAt", ignore = true)
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void updateEntity(UserMasterUpdateRequest request, @MappingTarget UserMaster user);

    @Mapping(target = "role", source = "role.roleName")
    @Mapping(target = "roleUid", source = "role.uid")
    @Mapping(target = "department", source = "department.departmentName")
    @Mapping(target = "departmentUid", source = "department.uid")
    @Mapping(target = "createdByUid", source = "createdBy")
    UserMasterResponse toResponse(UserMaster user);

    List<UserMasterResponse> toResponseList(List<UserMaster> users);

    // createdBy is an Optional<UserMaster> on the audited base entity
    default String toUid(Optional<UserMaster> user) {
        return user.map(UserMaster::getUid).orElse(null);
    }

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
