package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.YarnGroupMasterRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.YarnGroupMasterResponse;
import D.A.P.ERP.service.YarnGroupMasterService;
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
@RequestMapping("/api/v1/yarn-groups")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class YarnGroupMasterController {

    private final YarnGroupMasterService yarnGroupMasterService;

    @PostMapping
    public ResponseEntity<YarnGroupMasterResponse> create(@Valid @RequestBody YarnGroupMasterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(yarnGroupMasterService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<YarnGroupMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(yarnGroupMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<YarnGroupMasterResponse>> getAll() {
        return ResponseEntity.ok(yarnGroupMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<YarnGroupMasterResponse> updateByUid(@PathVariable String uid,
                                                     @Valid @RequestBody YarnGroupMasterRequest request) {
        return ResponseEntity.ok(yarnGroupMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        yarnGroupMasterService.deleteByUid(uid);
        return ResponseEntity.ok(
                MessageResponse.of(HttpStatus.OK.value(), "Yarn group deleted successfully with uid: " + uid));
    }
}
