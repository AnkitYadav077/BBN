package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.LoomTypeMasterRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.LoomTypeMasterResponse;
import D.A.P.ERP.service.LoomTypeMasterService;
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
@RequestMapping("/api/v1/loom-types")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class LoomTypeMasterController {

    private final LoomTypeMasterService loomTypeMasterService;

    @PostMapping
    public ResponseEntity<LoomTypeMasterResponse> create(@Valid @RequestBody LoomTypeMasterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(loomTypeMasterService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<LoomTypeMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(loomTypeMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<LoomTypeMasterResponse>> getAll() {
        return ResponseEntity.ok(loomTypeMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<LoomTypeMasterResponse> updateByUid(@PathVariable String uid,
                                                   @Valid @RequestBody LoomTypeMasterRequest request) {
        return ResponseEntity.ok(loomTypeMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        loomTypeMasterService.deleteByUid(uid);
        return ResponseEntity.ok(
                MessageResponse.of(HttpStatus.OK.value(), "Loom type deleted successfully with uid: " + uid));
    }
}
