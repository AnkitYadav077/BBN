package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.SubItemMasterCreateRequest;
import D.A.P.ERP.payload.request.SubItemMasterUpdateRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.SubItemMasterResponse;
import D.A.P.ERP.service.SubItemMasterService;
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
@RequestMapping("/api/v1/sub-items")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class SubItemMasterController {

    private final SubItemMasterService subItemMasterService;

    @PostMapping
    public ResponseEntity<SubItemMasterResponse> create(
            @Valid @RequestBody SubItemMasterCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(subItemMasterService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<SubItemMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(subItemMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<SubItemMasterResponse>> getAll() {
        return ResponseEntity.ok(subItemMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<SubItemMasterResponse> updateByUid(@PathVariable String uid,
                                                     @Valid @RequestBody SubItemMasterUpdateRequest request) {
        return ResponseEntity.ok(subItemMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        subItemMasterService.deleteByUid(uid);
        return ResponseEntity.ok(
                MessageResponse.of(HttpStatus.OK.value(), "Sub item deleted successfully with uid: " + uid));
    }
}
