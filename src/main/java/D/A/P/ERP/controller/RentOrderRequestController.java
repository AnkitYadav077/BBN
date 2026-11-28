package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.RejectRequest;
import D.A.P.ERP.payload.request.RentOrderRequestBody;
import D.A.P.ERP.payload.response.RentOrderRequestResponse;
import D.A.P.ERP.service.RentOrderRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Rent orders waiting for approval. Anyone logged in raises and follows requests; only an ADMIN or
 * SUPER_ADMIN approves or rejects them. Every {ref} takes the request's uid or its number, e.g. RQ-1.
 */
@RestController
@RequestMapping("/api/v1/rent-order-requests")
@RequiredArgsConstructor
public class RentOrderRequestController {

    private final RentOrderRequestService requestService;

    /**
     * Asks for a new rent order. It becomes one when approved.
     */
    @PostMapping
    public ResponseEntity<RentOrderRequestResponse> requestNew(@Valid @RequestBody RentOrderRequestBody body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(requestService.requestNew(body));
    }

    // ?status=PENDING gives the approval queue
    @GetMapping
    public ResponseEntity<List<RentOrderRequestResponse>> getAll(@RequestParam(required = false) String status) {
        return ResponseEntity.ok(requestService.getAll(status));
    }

    @GetMapping("/{ref}")
    public ResponseEntity<RentOrderRequestResponse> get(@PathVariable String ref) {
        return ResponseEntity.ok(requestService.get(ref));
    }

    /**
     * Replaces what a pending request asks for. Whoever raised it, or an admin.
     */
    @PutMapping("/{ref}")
    public ResponseEntity<RentOrderRequestResponse> change(@PathVariable String ref,
                                                           @Valid @RequestBody RentOrderRequestBody body) {
        return ResponseEntity.ok(requestService.change(ref, body));
    }

    @PostMapping("/{ref}/cancel")
    public ResponseEntity<RentOrderRequestResponse> cancel(@PathVariable String ref) {
        return ResponseEntity.ok(requestService.cancel(ref));
    }

    @PostMapping("/{ref}/approve")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<RentOrderRequestResponse> approve(@PathVariable String ref) {
        return ResponseEntity.ok(requestService.approve(ref));
    }

    @PostMapping("/{ref}/reject")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<RentOrderRequestResponse> reject(@PathVariable String ref,
                                                           @Valid @RequestBody RejectRequest body) {
        return ResponseEntity.ok(requestService.reject(ref, body));
    }
}
