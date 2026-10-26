package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.ColourMasterRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.ColourMasterResponse;
import D.A.P.ERP.service.ColourMasterService;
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
@RequestMapping("/api/v1/colours")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class ColourMasterController {

    private final ColourMasterService colourMasterService;

    @PostMapping
    public ResponseEntity<ColourMasterResponse> create(@Valid @RequestBody ColourMasterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(colourMasterService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<ColourMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(colourMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<ColourMasterResponse>> getAll() {
        return ResponseEntity.ok(colourMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<ColourMasterResponse> updateByUid(@PathVariable String uid,
                                                   @Valid @RequestBody ColourMasterRequest request) {
        return ResponseEntity.ok(colourMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        colourMasterService.deleteByUid(uid);
        return ResponseEntity.ok(
                MessageResponse.of(HttpStatus.OK.value(), "Colour deleted successfully with uid: " + uid));
    }
}
