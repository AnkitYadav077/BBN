package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.PlantUnitMasterRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.PlantUnitMasterResponse;
import D.A.P.ERP.service.PlantUnitMasterService;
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
@RequestMapping("/api/v1/plant-units")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class PlantUnitMasterController {

    private final PlantUnitMasterService plantUnitMasterService;

    @PostMapping
    public ResponseEntity<PlantUnitMasterResponse> create(@Valid @RequestBody PlantUnitMasterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(plantUnitMasterService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<PlantUnitMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(plantUnitMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<PlantUnitMasterResponse>> getAll() {
        return ResponseEntity.ok(plantUnitMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<PlantUnitMasterResponse> updateByUid(@PathVariable String uid,
                                                               @Valid @RequestBody PlantUnitMasterRequest request) {
        return ResponseEntity.ok(plantUnitMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        plantUnitMasterService.deleteByUid(uid);
        return ResponseEntity.ok(
                MessageResponse.of(HttpStatus.OK.value(), "Plant unit deleted successfully with uid: " + uid));
    }
}
