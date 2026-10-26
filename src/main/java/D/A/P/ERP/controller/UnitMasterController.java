package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.UnitMasterCreateRequest;
import D.A.P.ERP.payload.request.UnitMasterUpdateRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.UnitMasterResponse;
import D.A.P.ERP.service.UnitMasterService;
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
@RequestMapping("/api/v1/units")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class UnitMasterController {

    private final UnitMasterService unitMasterService;

    @PostMapping
    public ResponseEntity<UnitMasterResponse> create(@Valid @RequestBody UnitMasterCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(unitMasterService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<UnitMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(unitMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<UnitMasterResponse>> getAll() {
        return ResponseEntity.ok(unitMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<UnitMasterResponse> updateByUid(@PathVariable String uid,
                                                          @Valid @RequestBody UnitMasterUpdateRequest request) {
        return ResponseEntity.ok(unitMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        unitMasterService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(), "Unit deleted successfully with uid: " + uid));
    }
}
