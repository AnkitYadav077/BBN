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

    // passwordHash and createdByAdmin are set by the service
    @IgnoreBaseEntityFields
    @Mapping(target = "passwordHash", ignore = true)
    @Mapping(target = "passwordChangedAt", ignore = true)
    @Mapping(target = "createdByAdmin", ignore = true)
    UserMaster toEntity(UserMasterCreateRequest request);

    @IgnoreBaseEntityFields
    @Mapping(target = "role", constant = "SUPER_ADMIN")
    @Mapping(target = "passwordHash", ignore = true)
    @Mapping(target = "passwordChangedAt", ignore = true)
    @Mapping(target = "createdByAdmin", ignore = true)
    UserMaster toEntity(SuperAdminCreateRequest request);

    // login id, password and creating admin are fixed after creation
    @IgnoreBaseEntityFields
    @Mapping(target = "loginId", ignore = true)
    @Mapping(target = "passwordHash", ignore = true)
    @Mapping(target = "passwordChangedAt", ignore = true)
    @Mapping(target = "createdByAdmin", ignore = true)
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void updateEntity(UserMasterUpdateRequest request, @MappingTarget UserMaster user);

    @Mapping(target = "createdByAdminUid", source = "createdByAdmin.uid")
    UserMasterResponse toResponse(UserMaster user);

    List<UserMasterResponse> toResponseList(List<UserMaster> users);

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
