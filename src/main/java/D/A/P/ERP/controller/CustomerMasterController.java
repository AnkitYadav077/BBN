package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.CustomerMasterCreateRequest;
import D.A.P.ERP.payload.request.CustomerMasterUpdateRequest;
import D.A.P.ERP.payload.response.CustomerMasterResponse;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.service.CustomerMasterService;
import D.A.P.ERP.payload.request.BulkRequest;
import D.A.P.ERP.payload.request.BulkUpdateItem;
import D.A.P.ERP.payload.request.BulkDeleteRequest;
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
@RequestMapping("/api/v1/customers")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class CustomerMasterController {

    private final CustomerMasterService customerService;

    @PostMapping
    public ResponseEntity<CustomerMasterResponse> create(@Valid @RequestBody CustomerMasterCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(customerService.create(request));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<CustomerMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(customerService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<CustomerMasterResponse>> getAll() {
        return ResponseEntity.ok(customerService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<CustomerMasterResponse> updateByUid(@PathVariable String uid,
                                                   @Valid @RequestBody CustomerMasterUpdateRequest request) {
        return ResponseEntity.ok(customerService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        customerService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(),
                "Customer deleted successfully with uid: " + uid));
    }

    // bulk: all rows saved or none; a bad row answers with its own error, prefixed "Row N: "

    @PostMapping("/bulk")
    public ResponseEntity<List<CustomerMasterResponse>> createAll(@Valid @RequestBody BulkRequest<CustomerMasterCreateRequest> request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(customerService.createAll(request.items()));
    }

    @PatchMapping("/bulk")
    public ResponseEntity<List<CustomerMasterResponse>> updateAll(
            @Valid @RequestBody BulkRequest<BulkUpdateItem<CustomerMasterUpdateRequest>> request) {
        return ResponseEntity.ok(customerService.updateAll(request.items()));
    }

    @DeleteMapping("/bulk")
    public ResponseEntity<MessageResponse> deleteAll(@Valid @RequestBody BulkDeleteRequest request) {
        int deleted = customerService.deleteAll(request.uids());
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(), deleted + (deleted == 1 ? " customer" : " customers") + " deleted successfully"));
    }
}
