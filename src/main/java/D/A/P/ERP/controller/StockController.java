package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.BulkRequest;
import D.A.P.ERP.payload.request.BulkUpdateItem;
import D.A.P.ERP.payload.request.StockCreateRequest;
import D.A.P.ERP.payload.request.StockFilter;
import D.A.P.ERP.payload.request.StockUpdateRequest;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.StockResponse;
import D.A.P.ERP.payload.response.StockSummaryResponse;
import D.A.P.ERP.service.StockService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Stock per item. Only the total is ever sent; in stock, reserved, available and in use are
 * worked out by the server and come back in every response.
 */
@RestController
@RequestMapping("/api/v1/stocks")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class StockController {

    private final StockService stockService;

    @PostMapping
    public ResponseEntity<StockResponse> create(@Valid @RequestBody StockCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(stockService.create(request));
    }

    /**
     * The stock list. Every filter is optional and they can be mixed; a uid filter takes one value
     * or several, repeated or comma separated, e.g. ?view=available&colorUid=A,B&sizeUid=C
     */
    @GetMapping
    public ResponseEntity<List<StockResponse>> getAll(@Valid @ModelAttribute StockFilter filter) {
        return ResponseEntity.ok(stockService.getAll(filter));
    }

    /**
     * Tab counts and column totals under the same filters as the list.
     */
    @GetMapping("/summary")
    public ResponseEntity<StockSummaryResponse> summary(@Valid @ModelAttribute StockFilter filter) {
        return ResponseEntity.ok(stockService.summary(filter));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<StockResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(stockService.getByUid(uid));
    }

    // the stock of one item, looked up by the item rather than the stock row
    @GetMapping("/item/{itemUid}")
    public ResponseEntity<StockResponse> getByItem(@PathVariable String itemUid) {
        return ResponseEntity.ok(stockService.getByItem(itemUid));
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<StockResponse> updateTotal(@PathVariable String uid,
                                                     @Valid @RequestBody StockUpdateRequest request) {
        return ResponseEntity.ok(stockService.updateTotal(uid, request));
    }

    // bulk edit of totals: all rows saved or none; a bad row answers with its own error, prefixed "Row N: "
    @PatchMapping("/bulk")
    public ResponseEntity<List<StockResponse>> updateTotals(
            @Valid @RequestBody BulkRequest<BulkUpdateItem<StockUpdateRequest>> request) {
        return ResponseEntity.ok(stockService.updateTotals(request.items()));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        stockService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(), "Stock deleted successfully with uid: " + uid));
    }
}
