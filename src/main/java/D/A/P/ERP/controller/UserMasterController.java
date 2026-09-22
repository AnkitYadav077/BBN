package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.LoginIdUpdateRequest;
import D.A.P.ERP.payload.request.PasswordUpdateRequest;
import D.A.P.ERP.payload.request.UserMasterCreateRequest;
import D.A.P.ERP.payload.request.UserMasterUpdateRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.UserMasterResponse;
import D.A.P.ERP.service.UserMasterService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserMasterController {

    private final UserMasterService userMasterService;

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<UserMasterResponse> create(@Valid @RequestBody UserMasterCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userMasterService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<UserMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(userMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<UserMasterResponse>> getAll() {
        return ResponseEntity.ok(userMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<UserMasterResponse> updateByUid(@PathVariable String uid,
                                                          @Valid @RequestBody UserMasterUpdateRequest request) {
        return ResponseEntity.ok(userMasterService.updateByUid(uid, request));
    }

    @PatchMapping("/{uid}/password")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<MessageResponse> updatePassword(@PathVariable String uid,
                                                          @Valid @RequestBody PasswordUpdateRequest request) {
        userMasterService.updatePassword(uid, request);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(), "Password updated successfully for uid: " + uid));
    }

    @PatchMapping("/{uid}/login-id")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<MessageResponse> updateLoginId(@PathVariable String uid,
                                                         @Valid @RequestBody LoginIdUpdateRequest request) {
        userMasterService.updateLoginId(uid, request);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(), "Login id updated successfully for uid: " + uid));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        userMasterService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(), "User deleted successfully with uid: " + uid));
    }
}
