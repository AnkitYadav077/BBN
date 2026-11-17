package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.ProductionOrderCreateRequest;
import D.A.P.ERP.payload.request.ProductionOrderUpdateRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.ProductionOrderResponse;
import D.A.P.ERP.payload.response.ProductionPlanResponse;
import D.A.P.ERP.payload.response.ProductionSrOptionResponse;
import D.A.P.ERP.service.ProductionOrderService;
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
@RequestMapping("/api/v1/production-orders")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class ProductionOrderController {

    private final ProductionOrderService productionOrderService;

    /**
     * The screen's first call: pick a buyer, get that buyer's approved SR orders to choose from.
     */
    @GetMapping("/buyers/{buyerUid}/sr-orders")
    public ResponseEntity<List<ProductionSrOptionResponse>> getSrOrdersByBuyer(
            @PathVariable String buyerUid) {
        return ResponseEntity.ok(productionOrderService.getSrOrdersByBuyer(buyerUid));
    }

    /**
     * The screen's second call: pick an SR order, get every SKU on it with every production stage
     * it runs through, how many pieces are left at each, and what one piece takes there.
     * <p>
     * Every stage comes back unless {@code pstageUid} narrows it to one, so changing the stage on
     * the screen needs no further call.
     */
    @GetMapping("/plan/{srOrderUid}")
    public ResponseEntity<ProductionPlanResponse> getPlan(
            @PathVariable String srOrderUid,
            @RequestParam(required = false) String pstageUid) {
        return ResponseEntity.ok(productionOrderService.getPlan(srOrderUid, pstageUid));
    }

    /**
     * Cuts the order a save asks for.
     * <p>
     * One order, not a list: a production order carries one vendor and one stage, both of which
     * are on the request rather than on its lines.
     */
    @PostMapping
    public ResponseEntity<ProductionOrderResponse> create(
            @Valid @RequestBody ProductionOrderCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(productionOrderService.create(request));
    }

    /**
     * The orders an admin has approved, or the ones still waiting. These come before /{uid} so
     * that "approved" is not read as a uid.
     */
    @GetMapping("/approved")
    public ResponseEntity<List<ProductionOrderResponse>> getApproved() {
        return ResponseEntity.ok(productionOrderService.getByApproved(true));
    }

    @GetMapping("/unapproved")
    public ResponseEntity<List<ProductionOrderResponse>> getUnapproved() {
        return ResponseEntity.ok(productionOrderService.getByApproved(false));
    }

    /**
     * Every production order cut against one SR order, whatever vendor or stage.
     */
    @GetMapping("/by-sr-order/{srOrderUid}")
    public ResponseEntity<List<ProductionOrderResponse>> getBySrOrder(
            @PathVariable String srOrderUid) {
        return ResponseEntity.ok(productionOrderService.getBySrOrderUid(srOrderUid));
    }

    @PatchMapping("/{uid}/approve")
    public ResponseEntity<ProductionOrderResponse> approve(@PathVariable String uid) {
        return ResponseEntity.ok(productionOrderService.approve(uid));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<ProductionOrderResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(productionOrderService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<ProductionOrderResponse>> getAll() {
        return ResponseEntity.ok(productionOrderService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<ProductionOrderResponse> updateByUid(
            @PathVariable String uid, @Valid @RequestBody ProductionOrderUpdateRequest request) {
        return ResponseEntity.ok(productionOrderService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        productionOrderService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(),
                "Production order deleted successfully with uid: " + uid));
    }
}
