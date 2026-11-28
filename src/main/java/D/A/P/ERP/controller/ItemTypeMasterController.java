package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.ItemTypeMasterCreateRequest;
import D.A.P.ERP.payload.request.ItemTypeMasterUpdateRequest;
import D.A.P.ERP.payload.response.ItemTypeMasterResponse;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.service.ItemTypeMasterService;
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
@RequestMapping("/api/v1/item-types")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class ItemTypeMasterController {

    private final ItemTypeMasterService itemTypeService;

    @PostMapping
    public ResponseEntity<ItemTypeMasterResponse> create(@Valid @RequestBody ItemTypeMasterCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(itemTypeService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<ItemTypeMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(itemTypeService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<ItemTypeMasterResponse>> getAll() {
        return ResponseEntity.ok(itemTypeService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<ItemTypeMasterResponse> updateByUid(@PathVariable String uid,
                                                   @Valid @RequestBody ItemTypeMasterUpdateRequest request) {
        return ResponseEntity.ok(itemTypeService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        itemTypeService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(),
                "Item type deleted successfully with uid: " + uid));
    }

    // bulk: all rows saved or none; a bad row answers with its own error, prefixed "Row N: "

    @PostMapping("/bulk")
    public ResponseEntity<List<ItemTypeMasterResponse>> createAll(@Valid @RequestBody BulkRequest<ItemTypeMasterCreateRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(itemTypeService.createAll(request.items()));
    }

    @PatchMapping("/bulk")
    public ResponseEntity<List<ItemTypeMasterResponse>> updateAll(
            @Valid @RequestBody BulkRequest<BulkUpdateItem<ItemTypeMasterUpdateRequest>> request) {
        return ResponseEntity.ok(itemTypeService.updateAll(request.items()));
    }

    @DeleteMapping("/bulk")
    public ResponseEntity<MessageResponse> deleteAll(@Valid @RequestBody BulkDeleteRequest request) {
        int deleted = itemTypeService.deleteAll(request.uids());
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(), deleted + (deleted == 1 ? " item type" : " item types") + " deleted successfully"));
    }
}
