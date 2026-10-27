package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.PStageMasterRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.PStageMasterResponse;
import D.A.P.ERP.service.PStageMasterService;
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
@RequestMapping("/api/v1/pstages")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class PStageMasterController {

    private final PStageMasterService pstageMasterService;

    @PostMapping
    public ResponseEntity<PStageMasterResponse> create(@Valid @RequestBody PStageMasterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pstageMasterService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<PStageMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(pstageMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<PStageMasterResponse>> getAll() {
        return ResponseEntity.ok(pstageMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<PStageMasterResponse> updateByUid(@PathVariable String uid,
                                                            @Valid @RequestBody PStageMasterRequest request) {
        return ResponseEntity.ok(pstageMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        pstageMasterService.deleteByUid(uid);
        return ResponseEntity.ok(
                MessageResponse.of(HttpStatus.OK.value(), "Production stage deleted successfully with uid: " + uid));
    }
}
