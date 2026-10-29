package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.MiscellaneousMasterCreateRequest;
import D.A.P.ERP.payload.request.MiscellaneousMasterUpdateRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.MiscellaneousMasterResponse;
import D.A.P.ERP.service.MiscellaneousMasterService;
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
@RequestMapping("/api/v1/miscellaneous-items")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class MiscellaneousMasterController {

    private final MiscellaneousMasterService miscellaneousMasterService;

    @PostMapping
    public ResponseEntity<MiscellaneousMasterResponse> create(
            @Valid @RequestBody MiscellaneousMasterCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(miscellaneousMasterService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<MiscellaneousMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(miscellaneousMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<MiscellaneousMasterResponse>> getAll() {
        return ResponseEntity.ok(miscellaneousMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<MiscellaneousMasterResponse> updateByUid(@PathVariable String uid,
                                                     @Valid @RequestBody MiscellaneousMasterUpdateRequest request) {
        return ResponseEntity.ok(miscellaneousMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        miscellaneousMasterService.deleteByUid(uid);
        return ResponseEntity.ok(
                MessageResponse.of(HttpStatus.OK.value(), "Miscellaneous item deleted successfully with uid: " + uid));
    }
}
