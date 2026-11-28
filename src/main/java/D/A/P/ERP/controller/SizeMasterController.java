package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.SizeMasterCreateRequest;
import D.A.P.ERP.payload.request.SizeMasterUpdateRequest;
import D.A.P.ERP.payload.response.SizeMasterResponse;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.service.SizeMasterService;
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
@RequestMapping("/api/v1/sizes")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class SizeMasterController {

    private final SizeMasterService sizeService;

    @PostMapping
    public ResponseEntity<SizeMasterResponse> create(@Valid @RequestBody SizeMasterCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(sizeService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<SizeMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(sizeService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<SizeMasterResponse>> getAll() {
        return ResponseEntity.ok(sizeService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<SizeMasterResponse> updateByUid(@PathVariable String uid,
                                                   @Valid @RequestBody SizeMasterUpdateRequest request) {
        return ResponseEntity.ok(sizeService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        sizeService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(),
                "Size deleted successfully with uid: " + uid));
    }

    // bulk: all rows saved or none; a bad row answers with its own error, prefixed "Row N: "

    @PostMapping("/bulk")
    public ResponseEntity<List<SizeMasterResponse>> createAll(@Valid @RequestBody BulkRequest<SizeMasterCreateRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(sizeService.createAll(request.items()));
    }

    @PatchMapping("/bulk")
    public ResponseEntity<List<SizeMasterResponse>> updateAll(
            @Valid @RequestBody BulkRequest<BulkUpdateItem<SizeMasterUpdateRequest>> request) {
        return ResponseEntity.ok(sizeService.updateAll(request.items()));
    }

    @DeleteMapping("/bulk")
    public ResponseEntity<MessageResponse> deleteAll(@Valid @RequestBody BulkDeleteRequest request) {
        int deleted = sizeService.deleteAll(request.uids());
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(), deleted + (deleted == 1 ? " size" : " sizes") + " deleted successfully"));
    }
}
