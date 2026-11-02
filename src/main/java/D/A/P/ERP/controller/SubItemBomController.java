package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.BomSubItemRequest;
import D.A.P.ERP.payload.request.BomSubItemUpdateRequest;
import D.A.P.ERP.payload.request.BomYarnRequest;
import D.A.P.ERP.payload.request.BomYarnUpdateRequest;
import D.A.P.ERP.payload.request.SubItemBomCreateRequest;
import D.A.P.ERP.payload.request.SubItemBomUpdateRequest;
import D.A.P.ERP.payload.response.BomSubItemResponse;
import D.A.P.ERP.payload.response.BomYarnResponse;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.SubItemBomResponse;
import D.A.P.ERP.service.SubItemBomService;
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
@RequestMapping("/api/v1/sub-item-boms")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class SubItemBomController {

    private final SubItemBomService subItemBomService;

    @PostMapping
    public ResponseEntity<SubItemBomResponse> create(
            @Valid @RequestBody SubItemBomCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(subItemBomService.create(request));
    }

    /**
     * The sub item BOMs an admin has approved, or the ones still waiting. These two come before
     * /{uid} so that "approved" is not read as a uid.
     */
    @GetMapping("/approved")
    public ResponseEntity<List<SubItemBomResponse>> getApproved() {
        return ResponseEntity.ok(subItemBomService.getByStatus(true));
    }

    @GetMapping("/unapproved")
    public ResponseEntity<List<SubItemBomResponse>> getUnapproved() {
        return ResponseEntity.ok(subItemBomService.getByStatus(false));
    }

    /**
     * The BOM of one sub item, found by the sub item rather than by the BOM - which is what a
     * screen showing a sub item has to hand.
     */
    @GetMapping("/by-sub-item/{subItemUid}")
    public ResponseEntity<SubItemBomResponse> getBySubItemUid(@PathVariable String subItemUid) {
        return ResponseEntity.ok(subItemBomService.getBySubItemUid(subItemUid));
    }

    /**
     * Approves a sub item BOM. Only a super admin or admin reaches this, like every API on this
     * class.
     */
    @PatchMapping("/{uid}/approve")
    public ResponseEntity<SubItemBomResponse> approve(@PathVariable String uid) {
        return ResponseEntity.ok(subItemBomService.approve(uid));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<SubItemBomResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(subItemBomService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<SubItemBomResponse>> getAll() {
        return ResponseEntity.ok(subItemBomService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<SubItemBomResponse> updateByUid(
            @PathVariable String uid, @Valid @RequestBody SubItemBomUpdateRequest request) {
        return ResponseEntity.ok(subItemBomService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        subItemBomService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(),
                "Sub item BOM deleted successfully with uid: " + uid));
    }

    // the two lists live under the BOM; neither has a resource of its own

    @GetMapping("/{uid}/yarns")
    public ResponseEntity<List<BomYarnResponse>> getYarns(@PathVariable String uid) {
        return ResponseEntity.ok(subItemBomService.getYarns(uid));
    }

    @PostMapping("/{uid}/yarns")
    public ResponseEntity<SubItemBomResponse> addYarn(@PathVariable String uid,
                                                      @Valid @RequestBody BomYarnRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(subItemBomService.addYarn(uid, request));
    }

    @PatchMapping("/{uid}/yarns/{lineUid}")
    public ResponseEntity<SubItemBomResponse> updateYarn(
            @PathVariable String uid, @PathVariable String lineUid,
            @Valid @RequestBody BomYarnUpdateRequest request) {
        return ResponseEntity.ok(subItemBomService.updateYarn(uid, lineUid, request));
    }

    @DeleteMapping("/{uid}/yarns/{lineUid}")
    public ResponseEntity<MessageResponse> deleteYarn(@PathVariable String uid,
                                                      @PathVariable String lineUid) {
        subItemBomService.deleteYarn(uid, lineUid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(),
                "Sub item BOM yarn line deleted successfully with uid: " + lineUid));
    }

    @GetMapping("/{uid}/sub-items")
    public ResponseEntity<List<BomSubItemResponse>> getSubItems(@PathVariable String uid) {
        return ResponseEntity.ok(subItemBomService.getSubItems(uid));
    }

    @PostMapping("/{uid}/sub-items")
    public ResponseEntity<SubItemBomResponse> addSubItem(
            @PathVariable String uid, @Valid @RequestBody BomSubItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(subItemBomService.addSubItem(uid, request));
    }

    @PatchMapping("/{uid}/sub-items/{lineUid}")
    public ResponseEntity<SubItemBomResponse> updateSubItem(
            @PathVariable String uid, @PathVariable String lineUid,
            @Valid @RequestBody BomSubItemUpdateRequest request) {
        return ResponseEntity.ok(subItemBomService.updateSubItem(uid, lineUid, request));
    }

    @DeleteMapping("/{uid}/sub-items/{lineUid}")
    public ResponseEntity<MessageResponse> deleteSubItem(@PathVariable String uid,
                                                         @PathVariable String lineUid) {
        subItemBomService.deleteSubItem(uid, lineUid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(),
                "Sub item BOM sub item line deleted successfully with uid: " + lineUid));
    }
}
