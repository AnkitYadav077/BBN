package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.VendorTypeMasterRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.VendorTypeMasterResponse;
import D.A.P.ERP.service.VendorTypeMasterService;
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
@RequestMapping("/api/v1/vendor-types")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class VendorTypeMasterController {

    private final VendorTypeMasterService vendorTypeMasterService;

    @PostMapping
    public ResponseEntity<VendorTypeMasterResponse> create(
            @Valid @RequestBody VendorTypeMasterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vendorTypeMasterService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<VendorTypeMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(vendorTypeMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<VendorTypeMasterResponse>> getAll() {
        return ResponseEntity.ok(vendorTypeMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<VendorTypeMasterResponse> updateByUid(
            @PathVariable String uid, @Valid @RequestBody VendorTypeMasterRequest request) {
        return ResponseEntity.ok(vendorTypeMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        vendorTypeMasterService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(),
                "Vendor type deleted successfully with uid: " + uid));
    }
}
