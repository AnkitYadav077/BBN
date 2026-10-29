package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.AccessoriesMasterCreateRequest;
import D.A.P.ERP.payload.request.AccessoriesMasterUpdateRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.AccessoriesMasterResponse;
import D.A.P.ERP.service.AccessoriesMasterService;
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
@RequestMapping("/api/v1/accessories")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class AccessoriesMasterController {

    private final AccessoriesMasterService accessoriesMasterService;

    @PostMapping
    public ResponseEntity<AccessoriesMasterResponse> create(
            @Valid @RequestBody AccessoriesMasterCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(accessoriesMasterService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<AccessoriesMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(accessoriesMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<AccessoriesMasterResponse>> getAll() {
        return ResponseEntity.ok(accessoriesMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<AccessoriesMasterResponse> updateByUid(@PathVariable String uid,
                                                     @Valid @RequestBody AccessoriesMasterUpdateRequest request) {
        return ResponseEntity.ok(accessoriesMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        accessoriesMasterService.deleteByUid(uid);
        return ResponseEntity.ok(
                MessageResponse.of(HttpStatus.OK.value(), "Accessory deleted successfully with uid: " + uid));
    }
}
