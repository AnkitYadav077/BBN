package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.RoleMasterRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.RoleMasterResponse;
import D.A.P.ERP.service.RoleMasterService;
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
@RequestMapping("/api/v1/roles")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class RoleMasterController {

    private final RoleMasterService roleMasterService;

    @PostMapping
    public ResponseEntity<RoleMasterResponse> create(@Valid @RequestBody RoleMasterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(roleMasterService.create(request));
    }

    @GetMapping
    public ResponseEntity<List<RoleMasterResponse>> getAll() {
        return ResponseEntity.ok(roleMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<RoleMasterResponse> updateByUid(@PathVariable String uid,
                                                          @Valid @RequestBody RoleMasterRequest request) {
        return ResponseEntity.ok(roleMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        roleMasterService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(), "Role deleted successfully with uid: " + uid));
    }
}
