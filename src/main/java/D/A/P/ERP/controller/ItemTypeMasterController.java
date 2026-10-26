package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.ItemTypeMasterRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.ItemTypeMasterResponse;
import D.A.P.ERP.service.ItemTypeMasterService;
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

    private final ItemTypeMasterService itemTypeMasterService;

    @PostMapping
    public ResponseEntity<ItemTypeMasterResponse> create(@Valid @RequestBody ItemTypeMasterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(itemTypeMasterService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<ItemTypeMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(itemTypeMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<ItemTypeMasterResponse>> getAll() {
        return ResponseEntity.ok(itemTypeMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<ItemTypeMasterResponse> updateByUid(@PathVariable String uid,
                                                   @Valid @RequestBody ItemTypeMasterRequest request) {
        return ResponseEntity.ok(itemTypeMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        itemTypeMasterService.deleteByUid(uid);
        return ResponseEntity.ok(
                MessageResponse.of(HttpStatus.OK.value(), "Item type deleted successfully with uid: " + uid));
    }
}
