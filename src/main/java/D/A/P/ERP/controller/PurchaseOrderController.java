package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.PurchaseOrderCreateRequest;
import D.A.P.ERP.payload.request.PurchaseOrderUpdateRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.PoRequirementResponse;
import D.A.P.ERP.payload.response.PurchaseOrderResponse;
import D.A.P.ERP.service.PurchaseOrderService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/purchase-orders")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class PurchaseOrderController {

    private final PurchaseOrderService purchaseOrderService;

    /**
     * What an SR order still needs buying, ready to cut an order from. This is the screen's
     * first call: pass the SR order and the kind of material, get a row per material with how
     * much is required, ordered and left.
     */
    @GetMapping("/requirements/{srOrderUid}")
    public ResponseEntity<PoRequirementResponse> getRequirements(
            @PathVariable String srOrderUid,
            @RequestParam(defaultValue = "YARN") String materialType,
            @RequestParam(defaultValue = "false") boolean withBom) {
        return ResponseEntity.ok(
                purchaseOrderService.getRequirements(srOrderUid, materialType, withBom));
    }

    /**
     * Cuts the orders one save asks for.
     * <p>
     * Always a list, even of one. A purchase order carries one supplier, so a save whose lines
     * name three suppliers comes back as three orders with three numbers, and one that names a
     * single supplier comes back as a list holding it.
     */
    @PostMapping
    public ResponseEntity<List<PurchaseOrderResponse>> create(
            @Valid @RequestBody PurchaseOrderCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(purchaseOrderService.create(request));
    }

    /**
     * The orders an admin has approved, or the ones still waiting. These come before /{uid} so
     * that "approved" is not read as a uid.
     */
    @GetMapping("/approved")
    public ResponseEntity<List<PurchaseOrderResponse>> getApproved() {
        return ResponseEntity.ok(purchaseOrderService.getByApproved(true));
    }

    @GetMapping("/unapproved")
    public ResponseEntity<List<PurchaseOrderResponse>> getUnapproved() {
        return ResponseEntity.ok(purchaseOrderService.getByApproved(false));
    }

    /**
     * Every purchase order cut against one SR order, whatever vendor it went to.
     */
    @GetMapping("/by-sr-order/{srOrderUid}")
    public ResponseEntity<List<PurchaseOrderResponse>> getBySrOrder(@PathVariable String srOrderUid) {
        return ResponseEntity.ok(purchaseOrderService.getBySrOrderUid(srOrderUid));
    }

    @PatchMapping("/{uid}/approve")
    public ResponseEntity<PurchaseOrderResponse> approve(@PathVariable String uid) {
        return ResponseEntity.ok(purchaseOrderService.approve(uid));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<PurchaseOrderResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(purchaseOrderService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<PurchaseOrderResponse>> getAll() {
        return ResponseEntity.ok(purchaseOrderService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<PurchaseOrderResponse> updateByUid(
            @PathVariable String uid, @Valid @RequestBody PurchaseOrderUpdateRequest request) {
        return ResponseEntity.ok(purchaseOrderService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        purchaseOrderService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(),
                "Purchase order deleted successfully with uid: " + uid));
    }
}
