package D.A.P.ERP.service;

import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.enums.Role;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.UserMasterMapper;
import D.A.P.ERP.payload.request.AdminCreateRequest;
import D.A.P.ERP.payload.request.UserMasterCreateRequest;
import D.A.P.ERP.payload.request.UserMasterUpdateRequest;
import D.A.P.ERP.payload.response.UserMasterResponse;
import D.A.P.ERP.repo.UserMasterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserMasterService extends BaseService {

    private static final String RESOURCE = "User";

    private final UserMasterRepository userMasterRepository;
    private final UserMasterMapper userMasterMapper;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public UserMasterResponse createAdmin(AdminCreateRequest request) {
        validateNewUser(request.email(), request.loginId(), request.phoneNo(),
                request.password(), request.confirmPassword());

        UserMaster admin = userMasterMapper.toEntity(request);
        admin.setPasswordHash(passwordEncoder.encode(request.password()));

        UserMaster saved = userMasterRepository.save(admin);
        log.info("Admin created: uid={}, loginId={}", saved.getUid(), saved.getLoginId());

        return userMasterMapper.toResponse(saved);
    }

    @Transactional
    public UserMasterResponse create(UserMasterCreateRequest request) {
        UserMaster admin = findAdminByUid(request.adminUid());
        validateNewUser(request.email(), request.loginId(), request.phoneNo(),
                request.password(), request.confirmPassword());

        UserMaster user = userMasterMapper.toEntity(request);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setCreatedByAdmin(admin);

        UserMaster saved = userMasterRepository.save(user);
        log.info("User created: uid={}, loginId={}, adminUid={}", saved.getUid(), saved.getLoginId(), admin.getUid());

        return userMasterMapper.toResponse(saved);
    }

    public UserMasterResponse getByUid(String uid) {
        UserMaster user = findByUid(uid);
        log.info("User fetched: uid={}", uid);

        return userMasterMapper.toResponse(user);
    }

    public List<UserMasterResponse> getAll() {
        List<UserMaster> users = userMasterRepository.findAll();
        log.info("All users fetched: count={}", users.size());

        return userMasterMapper.toResponseList(users);
    }

    @Transactional
    public UserMasterResponse updateByUid(String uid, UserMasterUpdateRequest request) {
        UserMaster user = findByUid(uid);

        if (request.email() != null && !request.email().equals(user.getEmail())) {
            validateUniqueEmail(request.email());
        }
        if (request.phoneNo() != null && !request.phoneNo().equals(user.getPhoneNo())) {
            validateUniquePhoneNo(request.phoneNo());
        }

        userMasterMapper.updateEntity(request, user);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        UserMaster updated = userMasterRepository.saveAndFlush(user);
        log.info("User updated: uid={}", uid);

        return userMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        UserMaster user = findByUid(uid);
        if (userMasterRepository.existsByCreatedByAdmin(user)) {
            throw new BadRequestException("Cannot delete admin with uid " + uid + " because it has created users");
        }

        userMasterRepository.delete(user);
        log.info("User deleted: uid={}", uid);
    }

    private UserMaster findByUid(String uid) {
        return userMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private UserMaster findAdminByUid(String adminUid) {
        UserMaster admin = userMasterRepository.findByUid(adminUid)
                .orElseThrow(() -> new ResourceNotFoundException("Admin", "uid", adminUid));
        if (admin.getRole() != Role.ADMIN) {
            throw new BadRequestException("User with uid " + adminUid + " is not an admin");
        }
        return admin;
    }

    private void validateNewUser(String email, String loginId, String phoneNo,
                                 String password, String confirmPassword) {
        validatePasswordMatch(password, confirmPassword);
        validateUniqueEmail(email);
        validateUniqueLoginId(loginId);
        validateUniquePhoneNo(phoneNo);
    }

    private void validatePasswordMatch(String password, String confirmPassword) {
        if (!Objects.equals(password, confirmPassword)) {
            throw new BadRequestException("Password and confirm password do not match");
        }
    }

    private void validateUniqueEmail(String email) {
        if (userMasterRepository.existsByEmail(email)) {
            throw new DuplicateResourceException(RESOURCE, "email", email);
        }
    }

    private void validateUniqueLoginId(String loginId) {
        if (userMasterRepository.existsByLoginId(loginId)) {
            throw new DuplicateResourceException(RESOURCE, "loginId", loginId);
        }
    }

    private void validateUniquePhoneNo(String phoneNo) {
        if (phoneNo != null && userMasterRepository.existsByPhoneNo(phoneNo)) {
            throw new DuplicateResourceException(RESOURCE, "phoneNo", phoneNo);
        }
    }
}
