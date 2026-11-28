package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.QualityMasterCreateRequest;
import D.A.P.ERP.payload.request.QualityMasterUpdateRequest;
import D.A.P.ERP.payload.response.QualityMasterResponse;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.service.QualityMasterService;
import D.A.P.ERP.payload.request.BulkRequest;
import D.A.P.ERP.payload.request.BulkUpdateItem;
import D.A.P.ERP.payload.request.BulkDeleteRequest;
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

    private final QualityMasterService qualityService;

    @PostMapping
    public ResponseEntity<QualityMasterResponse> create(@Valid @RequestBody QualityMasterCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(qualityService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<QualityMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(qualityService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<QualityMasterResponse>> getAll() {
        return ResponseEntity.ok(qualityService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<QualityMasterResponse> updateByUid(@PathVariable String uid,
                                                   @Valid @RequestBody QualityMasterUpdateRequest request) {
        return ResponseEntity.ok(qualityService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        qualityService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(),
                "Quality deleted successfully with uid: " + uid));
    }

    // bulk: all rows saved or none; a bad row answers with its own error, prefixed "Row N: "

    @PostMapping("/bulk")
    public ResponseEntity<List<QualityMasterResponse>> createAll(@Valid @RequestBody BulkRequest<QualityMasterCreateRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(qualityService.createAll(request.items()));
    }

    @PatchMapping("/bulk")
    public ResponseEntity<List<QualityMasterResponse>> updateAll(
            @Valid @RequestBody BulkRequest<BulkUpdateItem<QualityMasterUpdateRequest>> request) {
        return ResponseEntity.ok(qualityService.updateAll(request.items()));
    }

    @DeleteMapping("/bulk")
    public ResponseEntity<MessageResponse> deleteAll(@Valid @RequestBody BulkDeleteRequest request) {
        int deleted = qualityService.deleteAll(request.uids());
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(), deleted + (deleted == 1 ? " quality" : " qualities") + " deleted successfully"));
    }
}
