package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.ShapeMasterRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.ShapeMasterResponse;
import D.A.P.ERP.service.ShapeMasterService;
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
@RequestMapping("/api/v1/shapes")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class ShapeMasterController {

    private final ShapeMasterService shapeMasterService;

    @PostMapping
    public ResponseEntity<ShapeMasterResponse> create(@Valid @RequestBody ShapeMasterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(shapeMasterService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<ShapeMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(shapeMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<ShapeMasterResponse>> getAll() {
        return ResponseEntity.ok(shapeMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<ShapeMasterResponse> updateByUid(@PathVariable String uid,
                                                   @Valid @RequestBody ShapeMasterRequest request) {
        return ResponseEntity.ok(shapeMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        shapeMasterService.deleteByUid(uid);
        return ResponseEntity.ok(
                MessageResponse.of(HttpStatus.OK.value(), "Shape deleted successfully with uid: " + uid));
    }
}
