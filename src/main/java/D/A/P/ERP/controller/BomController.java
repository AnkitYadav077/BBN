package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.BomAccessoryRequest;
import D.A.P.ERP.payload.request.BomAccessoryUpdateRequest;
import D.A.P.ERP.payload.request.BomCreateRequest;
import D.A.P.ERP.payload.request.BomSubItemRequest;
import D.A.P.ERP.payload.request.BomSubItemUpdateRequest;
import D.A.P.ERP.payload.request.BomUpdateRequest;
import D.A.P.ERP.payload.request.BomYarnRequest;
import D.A.P.ERP.payload.request.BomYarnUpdateRequest;
import D.A.P.ERP.payload.response.BomAccessoryResponse;
import D.A.P.ERP.payload.response.BomResponse;
import D.A.P.ERP.payload.response.BomSubItemResponse;
import D.A.P.ERP.payload.response.BomYarnResponse;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.service.BomService;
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
@RequestMapping("/api/v1/boms")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class BomController {

    private final BomService bomService;

    @PostMapping
    public ResponseEntity<BomResponse> create(@Valid @RequestBody BomCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bomService.create(request));
    }

    /**
     * The BOMs an admin has approved. These two come before /{uid} so that "approved" is not
     * read as a uid.
     */
    @GetMapping("/approved")
    public ResponseEntity<List<BomResponse>> getApproved() {
        return ResponseEntity.ok(bomService.getByStatus(true));
    }

    @GetMapping("/unapproved")
    public ResponseEntity<List<BomResponse>> getUnapproved() {
        return ResponseEntity.ok(bomService.getByStatus(false));
    }

    /**
     * Approves a BOM. Only a super admin or admin reaches this, like every API on this class.
     */
    @PatchMapping("/{uid}/approve")
    public ResponseEntity<BomResponse> approve(@PathVariable String uid) {
        return ResponseEntity.ok(bomService.approve(uid));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<BomResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(bomService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<BomResponse>> getAll() {
        return ResponseEntity.ok(bomService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<BomResponse> updateByUid(@PathVariable String uid,
                                                   @Valid @RequestBody BomUpdateRequest request) {
        return ResponseEntity.ok(bomService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        bomService.deleteByUid(uid);
        return ResponseEntity.ok(
                MessageResponse.of(HttpStatus.OK.value(), "BOM deleted successfully with uid: " + uid));
    }

    // the three lists live under the BOM; none of them has a resource of its own

    @GetMapping("/{uid}/yarns")
    public ResponseEntity<List<BomYarnResponse>> getYarns(@PathVariable String uid) {
        return ResponseEntity.ok(bomService.getYarns(uid));
    }

    @PostMapping("/{uid}/yarns")
    public ResponseEntity<BomResponse> addYarn(@PathVariable String uid,
                                               @Valid @RequestBody BomYarnRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bomService.addYarn(uid, request));
    }

    @PatchMapping("/{uid}/yarns/{lineUid}")
    public ResponseEntity<BomResponse> updateYarn(@PathVariable String uid,
                                                  @PathVariable String lineUid,
                                                  @Valid @RequestBody BomYarnUpdateRequest request) {
        return ResponseEntity.ok(bomService.updateYarn(uid, lineUid, request));
    }

    @DeleteMapping("/{uid}/yarns/{lineUid}")
    public ResponseEntity<MessageResponse> deleteYarn(@PathVariable String uid,
                                                      @PathVariable String lineUid) {
        bomService.deleteYarn(uid, lineUid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(),
                "BOM yarn line deleted successfully with uid: " + lineUid));
    }

    @GetMapping("/{uid}/sub-items")
    public ResponseEntity<List<BomSubItemResponse>> getSubItems(@PathVariable String uid) {
        return ResponseEntity.ok(bomService.getSubItems(uid));
    }

    @PostMapping("/{uid}/sub-items")
    public ResponseEntity<BomResponse> addSubItem(@PathVariable String uid,
                                                  @Valid @RequestBody BomSubItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bomService.addSubItem(uid, request));
    }

    @PatchMapping("/{uid}/sub-items/{lineUid}")
    public ResponseEntity<BomResponse> updateSubItem(@PathVariable String uid,
                                                     @PathVariable String lineUid,
                                                     @Valid @RequestBody BomSubItemUpdateRequest request) {
        return ResponseEntity.ok(bomService.updateSubItem(uid, lineUid, request));
    }

    @DeleteMapping("/{uid}/sub-items/{lineUid}")
    public ResponseEntity<MessageResponse> deleteSubItem(@PathVariable String uid,
                                                         @PathVariable String lineUid) {
        bomService.deleteSubItem(uid, lineUid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(),
                "BOM sub item line deleted successfully with uid: " + lineUid));
    }

    @GetMapping("/{uid}/accessories")
    public ResponseEntity<List<BomAccessoryResponse>> getAccessories(@PathVariable String uid) {
        return ResponseEntity.ok(bomService.getAccessories(uid));
    }

    @PostMapping("/{uid}/accessories")
    public ResponseEntity<BomResponse> addAccessory(@PathVariable String uid,
                                                    @Valid @RequestBody BomAccessoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bomService.addAccessory(uid, request));
    }

    @PatchMapping("/{uid}/accessories/{lineUid}")
    public ResponseEntity<BomResponse> updateAccessory(@PathVariable String uid,
                                                       @PathVariable String lineUid,
                                                       @Valid @RequestBody BomAccessoryUpdateRequest request) {
        return ResponseEntity.ok(bomService.updateAccessory(uid, lineUid, request));
    }

    @DeleteMapping("/{uid}/accessories/{lineUid}")
    public ResponseEntity<MessageResponse> deleteAccessory(@PathVariable String uid,
                                                           @PathVariable String lineUid) {
        bomService.deleteAccessory(uid, lineUid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(),
                "BOM accessory line deleted successfully with uid: " + lineUid));
    }
}
