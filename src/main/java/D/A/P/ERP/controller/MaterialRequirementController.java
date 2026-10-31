package D.A.P.ERP.controller;

import D.A.P.ERP.payload.response.MaterialRequirementResponse;
import D.A.P.ERP.payload.response.MaterialRequirementSrResponse;
import D.A.P.ERP.service.MaterialRequirementService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/material-requirements")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class MaterialRequirementController {

    private final MaterialRequirementService materialRequirementService;

    /**
     * Every SR order, with enough on each to choose one from a list.
     */
    @GetMapping
    public ResponseEntity<List<MaterialRequirementSrResponse>> getOrders() {
        return ResponseEntity.ok(materialRequirementService.getOrders());
    }

    /**
     * What one order needs: each SKU with its materials, then the whole order added up.
     */
    @GetMapping("/{orderUid}")
    public ResponseEntity<MaterialRequirementResponse> getByOrderUid(@PathVariable String orderUid) {
        return ResponseEntity.ok(materialRequirementService.getByOrderUid(orderUid));
    }
}
