package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.GoodsOutwardCreateRequest;
import D.A.P.ERP.payload.response.GoodsOutwardResponse;
import D.A.P.ERP.payload.response.OutwardOrderResponse;
import D.A.P.ERP.payload.response.OutwardPendingOrderResponse;
import D.A.P.ERP.service.GoodsOutwardService;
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
 * Goods outward challans. The screen: pick an order from {@code /pending-orders}, load its lines
 * from {@code /orders/{ref}}, fill "sending now" per line and POST.
 */
@RestController
@RequestMapping("/api/v1/goods-outwards")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class GoodsOutwardController {

    private final GoodsOutwardService goodsOutwardService;

    // just id, uid and SR number of orders with something left to send
    @GetMapping("/pending-orders")
    public ResponseEntity<List<OutwardPendingOrderResponse>> pendingOrders() {
        return ResponseEntity.ok(goodsOutwardService.pendingOrders());
    }

    // one order's lines: ordered, sent earlier, remaining. {ref} is SR-1 or the order's uid
    @GetMapping("/orders/{ref}")
    public ResponseEntity<OutwardOrderResponse> order(@PathVariable String ref) {
        return ResponseEntity.ok(goodsOutwardService.order(ref));
    }

    @PostMapping
    public ResponseEntity<GoodsOutwardResponse> create(@Valid @RequestBody GoodsOutwardCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(goodsOutwardService.create(request));
    }

    // every challan, newest first; ?orderRef=SR-1 for one order's
    @GetMapping
    public ResponseEntity<List<GoodsOutwardResponse>> getAll(@RequestParam(required = false) String orderRef) {
        return ResponseEntity.ok(goodsOutwardService.getAll(orderRef));
    }

    // {ref} is OUT-1 or the challan's uid
    @GetMapping("/{ref}")
    public ResponseEntity<GoodsOutwardResponse> get(@PathVariable String ref) {
        return ResponseEntity.ok(goodsOutwardService.get(ref));
    }
}
