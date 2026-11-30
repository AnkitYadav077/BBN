package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.BillCreateRequest;
import D.A.P.ERP.payload.response.BillOrderResponse;
import D.A.P.ERP.payload.response.BillPreviewResponse;
import D.A.P.ERP.payload.response.BillResponse;
import D.A.P.ERP.payload.response.BillSummaryResponse;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.service.BillService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Rent bills. The screen: pick an order from {@code /orders}, load its hiring detail for a period
 * from {@code /orders/{ref}}, add discount, GST and other expenses, and POST. The register is
 * {@code GET /}, one bill for printing is {@code GET /{ref}}.
 */
@RestController
@RequestMapping("/api/v1/bills")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class BillController {

    private final BillService billService;

    // every rent order: SR number, customer, order date, and where its billing has got to
    @GetMapping("/orders")
    public ResponseEntity<List<BillOrderResponse>> orders() {
        return ResponseEntity.ok(billService.orders());
    }

    // the hiring detail for a period, nothing saved. {ref} is SR-1 or the order's uid;
    // without from/to it is the next period due
    @GetMapping("/orders/{ref}")
    public ResponseEntity<BillPreviewResponse> preview(
            @PathVariable String ref,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(billService.preview(ref, from, to));
    }

    @PostMapping
    public ResponseEntity<BillResponse> create(@Valid @RequestBody BillCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(billService.create(request));
    }

    // the bill register, newest first; ?orderRef=SR-1 for one order's
    @GetMapping
    public ResponseEntity<List<BillSummaryResponse>> getAll(@RequestParam(required = false) String orderRef) {
        return ResponseEntity.ok(billService.getAll(orderRef));
    }

    // {ref} is BL-1 or the bill's uid
    @GetMapping("/{ref}")
    public ResponseEntity<BillResponse> get(@PathVariable String ref) {
        return ResponseEntity.ok(billService.get(ref));
    }

    @DeleteMapping("/{ref}")
    public ResponseEntity<MessageResponse> delete(@PathVariable String ref) {
        billService.delete(ref);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(), "Bill " + ref + " deleted successfully"));
    }
}
