package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.OrderedItemRequest;
import D.A.P.ERP.payload.request.OrderedItemUpdateRequest;
import D.A.P.ERP.payload.request.SROrderCreateRequest;
import D.A.P.ERP.payload.request.SROrderUpdateRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.OrderedItemResponse;
import D.A.P.ERP.payload.response.SROrderBomResponse;
import D.A.P.ERP.payload.response.SROrderResponse;
import D.A.P.ERP.service.SROrderService;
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
@RequestMapping("/api/v1/sr-orders")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class SROrderController {

    private final SROrderService srOrderService;

    @PostMapping
    public ResponseEntity<SROrderResponse> create(@Valid @RequestBody SROrderCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(srOrderService.create(request));
    }

    // these two sit before /{uid} on purpose: Spring matches a fixed path ahead of a placeholder
    @GetMapping("/approved")
    public ResponseEntity<List<SROrderResponse>> getApproved() {
        return ResponseEntity.ok(srOrderService.getByApproved(true));
    }

    @GetMapping("/unapproved")
    public ResponseEntity<List<SROrderResponse>> getUnapproved() {
        return ResponseEntity.ok(srOrderService.getByApproved(false));
    }

    @PatchMapping("/{uid}/approve")
    public ResponseEntity<SROrderResponse> approve(@PathVariable String uid) {
        return ResponseEntity.ok(srOrderService.approve(uid));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<SROrderResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(srOrderService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<SROrderResponse>> getAll() {
        return ResponseEntity.ok(srOrderService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<SROrderResponse> updateByUid(@PathVariable String uid,
                                                       @Valid @RequestBody SROrderUpdateRequest request) {
        return ResponseEntity.ok(srOrderService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        srOrderService.deleteByUid(uid);
        return ResponseEntity.ok(
                MessageResponse.of(HttpStatus.OK.value(), "SR order deleted successfully with uid: " + uid));
    }

    // the lines of an order live under it; they have no resource of their own

    /**
     * Every line of the order with the BOM it is made to, or the types it could be made to.
     */
    @GetMapping("/{uid}/boms")
    public ResponseEntity<List<SROrderBomResponse>> getBoms(@PathVariable String uid) {
        return ResponseEntity.ok(srOrderService.getBoms(uid));
    }

    @GetMapping("/{uid}/items")
    public ResponseEntity<List<OrderedItemResponse>> getItems(@PathVariable String uid) {
        return ResponseEntity.ok(srOrderService.getItems(uid));
    }

    @PostMapping("/{uid}/items")
    public ResponseEntity<SROrderResponse> addItem(@PathVariable String uid,
                                                   @Valid @RequestBody OrderedItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(srOrderService.addItem(uid, request));
    }

    @PatchMapping("/{uid}/items/{itemUid}")
    public ResponseEntity<SROrderResponse> updateItem(@PathVariable String uid,
                                                      @PathVariable String itemUid,
                                                      @Valid @RequestBody OrderedItemUpdateRequest request) {
        return ResponseEntity.ok(srOrderService.updateItem(uid, itemUid, request));
    }

    @DeleteMapping("/{uid}/items/{itemUid}")
    public ResponseEntity<MessageResponse> deleteItem(@PathVariable String uid, @PathVariable String itemUid) {
        srOrderService.deleteItem(uid, itemUid);
        return ResponseEntity.ok(
                MessageResponse.of(HttpStatus.OK.value(), "SR order line deleted successfully with uid: " + itemUid));
    }
}
