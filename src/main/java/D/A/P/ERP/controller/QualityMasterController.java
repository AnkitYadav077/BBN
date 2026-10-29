package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.QualityMasterRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.QualityMasterResponse;
import D.A.P.ERP.service.QualityMasterService;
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
@RequestMapping("/api/v1/qualities")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class QualityMasterController {

    private final QualityMasterService qualityMasterService;

    @PostMapping
    public ResponseEntity<QualityMasterResponse> create(@Valid @RequestBody QualityMasterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(qualityMasterService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<QualityMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(qualityMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<QualityMasterResponse>> getAll() {
        return ResponseEntity.ok(qualityMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<QualityMasterResponse> updateByUid(@PathVariable String uid,
                                                     @Valid @RequestBody QualityMasterRequest request) {
        return ResponseEntity.ok(qualityMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        qualityMasterService.deleteByUid(uid);
        return ResponseEntity.ok(
                MessageResponse.of(HttpStatus.OK.value(), "Quality deleted successfully with uid: " + uid));
    }
}
