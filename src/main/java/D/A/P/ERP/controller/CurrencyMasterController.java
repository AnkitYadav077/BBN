package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.CurrencyMasterCreateRequest;
import D.A.P.ERP.payload.request.CurrencyMasterUpdateRequest;
import D.A.P.ERP.payload.response.CurrencyMasterResponse;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.service.CurrencyMasterService;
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
@RequestMapping("/api/v1/currencies")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class CurrencyMasterController {

    private final CurrencyMasterService currencyMasterService;

    @PostMapping
    public ResponseEntity<CurrencyMasterResponse> create(@Valid @RequestBody CurrencyMasterCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(currencyMasterService.create(request));
    }

    @GetMapping
    public ResponseEntity<List<CurrencyMasterResponse>> getAll() {
        return ResponseEntity.ok(currencyMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<CurrencyMasterResponse> updateByUid(@PathVariable String uid,
                                                              @Valid @RequestBody CurrencyMasterUpdateRequest request) {
        return ResponseEntity.ok(currencyMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        currencyMasterService.deleteByUid(uid);
        return ResponseEntity.ok(
                MessageResponse.of(HttpStatus.OK.value(), "Currency deleted successfully with uid: " + uid));
    }
}
