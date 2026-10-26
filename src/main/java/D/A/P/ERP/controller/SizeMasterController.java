package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.SizeMasterCreateRequest;
import D.A.P.ERP.payload.request.SizeMasterUpdateRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.SizeMasterResponse;
import D.A.P.ERP.service.SizeMasterService;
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
@RequestMapping("/api/v1/sizes")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class SizeMasterController {

    private final SizeMasterService sizeMasterService;

    @PostMapping
    public ResponseEntity<SizeMasterResponse> create(@Valid @RequestBody SizeMasterCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(sizeMasterService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<SizeMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(sizeMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<SizeMasterResponse>> getAll() {
        return ResponseEntity.ok(sizeMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<SizeMasterResponse> updateByUid(@PathVariable String uid,
                                                          @Valid @RequestBody SizeMasterUpdateRequest request) {
        return ResponseEntity.ok(sizeMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        sizeMasterService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(), "Size deleted successfully with uid: " + uid));
    }
}
