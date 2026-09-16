package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.AdminCreateRequest;
import D.A.P.ERP.payload.response.UserMasterResponse;
import D.A.P.ERP.service.UserMasterService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {

    private final UserMasterService userMasterService;

    @PostMapping
    public ResponseEntity<UserMasterResponse> create(@Valid @RequestBody AdminCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userMasterService.createAdmin(request));
    }
}
