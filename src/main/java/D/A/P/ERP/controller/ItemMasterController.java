package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.ItemMasterCreateRequest;
import D.A.P.ERP.payload.request.ItemMasterUpdateRequest;
import D.A.P.ERP.payload.response.ItemMasterResponse;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.service.ItemMasterService;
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
@RequestMapping("/api/v1/items")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class ItemMasterController {

    private final ItemMasterService itemService;

    @PostMapping
    public ResponseEntity<ItemMasterResponse> create(@Valid @RequestBody ItemMasterCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(itemService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<ItemMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(itemService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<ItemMasterResponse>> getAll() {
        return ResponseEntity.ok(itemService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<ItemMasterResponse> updateByUid(@PathVariable String uid,
                                                   @Valid @RequestBody ItemMasterUpdateRequest request) {
        return ResponseEntity.ok(itemService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        itemService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(),
                "Item deleted successfully with uid: " + uid));
    }

    // bulk: all rows saved or none; a bad row answers with its own error, prefixed "Row N: "

    @PostMapping("/bulk")
    public ResponseEntity<List<ItemMasterResponse>> createAll(@Valid @RequestBody BulkRequest<ItemMasterCreateRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(itemService.createAll(request.items()));
    }

    @PatchMapping("/bulk")
    public ResponseEntity<List<ItemMasterResponse>> updateAll(
            @Valid @RequestBody BulkRequest<BulkUpdateItem<ItemMasterUpdateRequest>> request) {
        return ResponseEntity.ok(itemService.updateAll(request.items()));
    }

    @DeleteMapping("/bulk")
    public ResponseEntity<MessageResponse> deleteAll(@Valid @RequestBody BulkDeleteRequest request) {
        int deleted = itemService.deleteAll(request.uids());
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(), deleted + (deleted == 1 ? " item" : " items") + " deleted successfully"));
    }
}
