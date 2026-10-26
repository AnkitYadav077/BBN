package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.SKUMasterCreateRequest;
import D.A.P.ERP.payload.request.SKUMasterUpdateRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.SKUMasterResponse;
import D.A.P.ERP.service.SKUMasterService;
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
@RequestMapping("/api/v1/skus")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class SKUMasterController {

    private final SKUMasterService skuMasterService;

    @PostMapping
    public ResponseEntity<SKUMasterResponse> create(@Valid @RequestBody SKUMasterCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(skuMasterService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<SKUMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(skuMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<SKUMasterResponse>> getAll() {
        return ResponseEntity.ok(skuMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<SKUMasterResponse> updateByUid(@PathVariable String uid,
                                                         @Valid @RequestBody SKUMasterUpdateRequest request) {
        return ResponseEntity.ok(skuMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        skuMasterService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(), "SKU deleted successfully with uid: " + uid));
    }
}
