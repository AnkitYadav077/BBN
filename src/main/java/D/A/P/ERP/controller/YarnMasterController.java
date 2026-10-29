package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.YarnMasterCreateRequest;
import D.A.P.ERP.payload.request.YarnMasterUpdateRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.YarnMasterResponse;
import D.A.P.ERP.service.YarnMasterService;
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
@RequestMapping("/api/v1/yarns")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class YarnMasterController {

    private final YarnMasterService yarnMasterService;

    @PostMapping
    public ResponseEntity<YarnMasterResponse> create(
            @Valid @RequestBody YarnMasterCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(yarnMasterService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<YarnMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(yarnMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<YarnMasterResponse>> getAll() {
        return ResponseEntity.ok(yarnMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<YarnMasterResponse> updateByUid(@PathVariable String uid,
                                                     @Valid @RequestBody YarnMasterUpdateRequest request) {
        return ResponseEntity.ok(yarnMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        yarnMasterService.deleteByUid(uid);
        return ResponseEntity.ok(
                MessageResponse.of(HttpStatus.OK.value(), "Yarn deleted successfully with uid: " + uid));
    }
}
