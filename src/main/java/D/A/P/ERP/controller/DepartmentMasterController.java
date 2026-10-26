package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.DepartmentMasterCreateRequest;
import D.A.P.ERP.payload.request.DepartmentMasterUpdateRequest;
import D.A.P.ERP.payload.response.DepartmentMasterResponse;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.service.DepartmentMasterService;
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
@RequestMapping("/api/v1/departments")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class DepartmentMasterController {

    private final DepartmentMasterService departmentMasterService;

    @PostMapping
    public ResponseEntity<DepartmentMasterResponse> create(@Valid @RequestBody DepartmentMasterCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(departmentMasterService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<DepartmentMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(departmentMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<DepartmentMasterResponse>> getAll() {
        return ResponseEntity.ok(departmentMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<DepartmentMasterResponse> updateByUid(@PathVariable String uid,
                                                                @Valid @RequestBody DepartmentMasterUpdateRequest request) {
        return ResponseEntity.ok(departmentMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        departmentMasterService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(), "Department deleted successfully with uid: " + uid));
    }
}
