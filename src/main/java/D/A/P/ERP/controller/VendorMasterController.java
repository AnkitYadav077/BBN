package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.VendorMasterRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.VendorMasterResponse;
import D.A.P.ERP.service.VendorMasterService;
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
@RequestMapping("/api/v1/vendors")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class VendorMasterController {

    private final VendorMasterService vendorMasterService;

    @PostMapping
    public ResponseEntity<VendorMasterResponse> create(@Valid @RequestBody VendorMasterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vendorMasterService.create(request));
    }

    /**
     * The vendors still in use, or the ones switched off. These two come before /{uid} so that
     * "active" is not read as a uid.
     */
    @GetMapping("/active")
    public ResponseEntity<List<VendorMasterResponse>> getActive() {
        return ResponseEntity.ok(vendorMasterService.getByStatus(true));
    }

    @GetMapping("/inactive")
    public ResponseEntity<List<VendorMasterResponse>> getInactive() {
        return ResponseEntity.ok(vendorMasterService.getByStatus(false));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<VendorMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(vendorMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<VendorMasterResponse>> getAll() {
        return ResponseEntity.ok(vendorMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<VendorMasterResponse> updateByUid(
            @PathVariable String uid, @Valid @RequestBody VendorMasterRequest request) {
        return ResponseEntity.ok(vendorMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        vendorMasterService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(),
                "Vendor deleted successfully with uid: " + uid));
    }
}
