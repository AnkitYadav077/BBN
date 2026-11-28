package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.ColorMasterCreateRequest;
import D.A.P.ERP.payload.request.ColorMasterUpdateRequest;
import D.A.P.ERP.payload.response.ColorMasterResponse;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.service.ColorMasterService;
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
@RequestMapping("/api/v1/colors")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class ColorMasterController {

    private final ColorMasterService colorService;

    @PostMapping
    public ResponseEntity<ColorMasterResponse> create(@Valid @RequestBody ColorMasterCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(colorService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<ColorMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(colorService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<ColorMasterResponse>> getAll() {
        return ResponseEntity.ok(colorService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<ColorMasterResponse> updateByUid(@PathVariable String uid,
                                                   @Valid @RequestBody ColorMasterUpdateRequest request) {
        return ResponseEntity.ok(colorService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        colorService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(),
                "Color deleted successfully with uid: " + uid));
    }

    // bulk: all rows saved or none; a bad row answers with its own error, prefixed "Row N: "

    @PostMapping("/bulk")
    public ResponseEntity<List<ColorMasterResponse>> createAll(@Valid @RequestBody BulkRequest<ColorMasterCreateRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(colorService.createAll(request.items()));
    }

    @PatchMapping("/bulk")
    public ResponseEntity<List<ColorMasterResponse>> updateAll(
            @Valid @RequestBody BulkRequest<BulkUpdateItem<ColorMasterUpdateRequest>> request) {
        return ResponseEntity.ok(colorService.updateAll(request.items()));
    }

    @DeleteMapping("/bulk")
    public ResponseEntity<MessageResponse> deleteAll(@Valid @RequestBody BulkDeleteRequest request) {
        int deleted = colorService.deleteAll(request.uids());
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(), deleted + (deleted == 1 ? " color" : " colors") + " deleted successfully"));
    }
}
