package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.RentOrderRequestBody;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.RentOrderRequestResponse;
import D.A.P.ERP.payload.response.RentOrderResponse;
import D.A.P.ERP.service.RentOrderRequestService;
import D.A.P.ERP.service.RentOrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Approved rent orders. They are only ever created or changed by approving a request (see
 * {@link RentOrderRequestController}); here they are read, a change to one is asked for, and an
 * admin can delete one. Every {ref} takes the order's uid or its number, e.g. SR-1.
 */
@RestController
@RequestMapping("/api/v1/rent-orders")
@RequiredArgsConstructor
public class RentOrderController {

    private final RentOrderService rentOrderService;
    private final RentOrderRequestService requestService;

    @GetMapping
    public ResponseEntity<List<RentOrderResponse>> getAll() {
        return ResponseEntity.ok(rentOrderService.getAll());
    }

    @GetMapping("/{ref}")
    public ResponseEntity<RentOrderResponse> get(@PathVariable String ref) {
        return ResponseEntity.ok(rentOrderService.get(ref));
    }

    /**
     * Asks for a change to this order. The order is untouched until the request is approved.
     */
    @PostMapping("/{ref}/change-requests")
    public ResponseEntity<RentOrderRequestResponse> requestChange(@PathVariable String ref,
                                                                  @Valid @RequestBody RentOrderRequestBody body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(requestService.requestChange(ref, body));
    }

    @DeleteMapping("/{ref}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<MessageResponse> delete(@PathVariable String ref) {
        rentOrderService.delete(ref);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(), "Rent order " + ref + " deleted successfully"));
    }
}
