package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.GoodsInwardCreateRequest;
import D.A.P.ERP.payload.response.GoodsInwardResponse;
import D.A.P.ERP.payload.response.InwardOrderResponse;
import D.A.P.ERP.payload.response.InwardPendingOrderResponse;
import D.A.P.ERP.service.GoodsInwardService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Goods inward (return) challans. The screen: pick an order from {@code /pending-orders}, load what
 * is out with the customer from {@code /orders/{ref}}, fill "return qty" per line and POST.
 */
@RestController
@RequestMapping("/api/v1/goods-inwards")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class GoodsInwardController {

    private final GoodsInwardService goodsInwardService;

    // just id, uid and SR number of orders with material still out with the customer
    @GetMapping("/pending-orders")
    public ResponseEntity<List<InwardPendingOrderResponse>> pendingOrders() {
        return ResponseEntity.ok(goodsInwardService.pendingOrders());
    }

    // one order's lines that went out: total out, returned earlier, with customer. {ref} is SR-1 or the uid
    @GetMapping("/orders/{ref}")
    public ResponseEntity<InwardOrderResponse> order(@PathVariable String ref) {
        return ResponseEntity.ok(goodsInwardService.order(ref));
    }

    @PostMapping
    public ResponseEntity<GoodsInwardResponse> create(@Valid @RequestBody GoodsInwardCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(goodsInwardService.create(request));
    }

    // every return challan, newest first; ?orderRef=SR-1 for one order's
    @GetMapping
    public ResponseEntity<List<GoodsInwardResponse>> getAll(@RequestParam(required = false) String orderRef) {
        return ResponseEntity.ok(goodsInwardService.getAll(orderRef));
    }

    // {ref} is IN-1 or the return challan's uid
    @GetMapping("/{ref}")
    public ResponseEntity<GoodsInwardResponse> get(@PathVariable String ref) {
        return ResponseEntity.ok(goodsInwardService.get(ref));
    }
}
