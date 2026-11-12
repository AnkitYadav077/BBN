package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.MaterialTypeMasterRequest;
import D.A.P.ERP.payload.response.MaterialTypeMasterResponse;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.service.MaterialTypeMasterService;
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
@RequestMapping("/api/v1/material-types")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class MaterialTypeMasterController {

    private final MaterialTypeMasterService materialTypeMasterService;

    @PostMapping
    public ResponseEntity<MaterialTypeMasterResponse> create(
            @Valid @RequestBody MaterialTypeMasterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(materialTypeMasterService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<MaterialTypeMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(materialTypeMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<MaterialTypeMasterResponse>> getAll() {
        return ResponseEntity.ok(materialTypeMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<MaterialTypeMasterResponse> updateByUid(
            @PathVariable String uid, @Valid @RequestBody MaterialTypeMasterRequest request) {
        return ResponseEntity.ok(materialTypeMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        materialTypeMasterService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(),
                "Material type deleted successfully with uid: " + uid));
    }
}
