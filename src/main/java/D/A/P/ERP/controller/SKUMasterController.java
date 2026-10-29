package D.A.P.ERP.controller;

import D.A.P.ERP.payload.request.SKUMasterCreateRequest;
import D.A.P.ERP.payload.request.SkuPstageRequest;
import D.A.P.ERP.payload.request.SkuPstageUpdateRequest;
import D.A.P.ERP.payload.request.SKUMasterUpdateRequest;
import D.A.P.ERP.payload.response.BomResponse;
import D.A.P.ERP.payload.response.MessageResponse;
import D.A.P.ERP.payload.response.SKUMasterResponse;
import D.A.P.ERP.payload.response.SkuImageResponse;
import D.A.P.ERP.payload.response.SkuPstageResponse;
import D.A.P.ERP.service.BomService;
import D.A.P.ERP.service.SKUMasterService;
import D.A.P.ERP.service.SkuImageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/skus")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
public class SKUMasterController {

    private final SKUMasterService skuMasterService;
    private final SkuImageService skuImageService;
    private final BomService bomService;

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SKUMasterResponse> create(@Valid @RequestBody SKUMasterCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(skuMasterService.create(request));
    }

    /**
     * Creates a SKU and uploads its picture in one call: the {@code sku} part carries the same
     * JSON the plain create takes, the {@code image} part the file. The image part is optional,
     * so this form works for a SKU without a picture too.
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<SKUMasterResponse> createWithImage(
            @Valid @RequestPart("sku") SKUMasterCreateRequest request,
            @RequestPart(name = "image", required = false) MultipartFile image) {
        return ResponseEntity.status(HttpStatus.CREATED).body(skuMasterService.create(request, image));
    }

    @GetMapping("/{uid}")
    public ResponseEntity<SKUMasterResponse> getByUid(@PathVariable String uid) {
        return ResponseEntity.ok(skuMasterService.getByUid(uid));
    }

    @GetMapping
    public ResponseEntity<List<SKUMasterResponse>> getAll() {
        return ResponseEntity.ok(skuMasterService.getAll());
    }

    @PatchMapping("/{uid}")
    public ResponseEntity<SKUMasterResponse> updateByUid(@PathVariable String uid,
                                                         @Valid @RequestBody SKUMasterUpdateRequest request) {
        return ResponseEntity.ok(skuMasterService.updateByUid(uid, request));
    }

    @DeleteMapping("/{uid}")
    public ResponseEntity<MessageResponse> deleteByUid(@PathVariable String uid) {
        skuMasterService.deleteByUid(uid);
        return ResponseEntity.ok(MessageResponse.of(HttpStatus.OK.value(), "SKU deleted successfully with uid: " + uid));
    }

    /**
     * Every BOM of this SKU - up to four, one per type. The BOMs themselves are managed under
     * /api/v1/boms; this is here because it is where people look for them.
     */
    @GetMapping("/{uid}/boms")
    public ResponseEntity<List<BomResponse>> getBoms(@PathVariable String uid) {
        return ResponseEntity.ok(bomService.getBySkuUid(uid));
    }

    // the one picture of a SKU lives under it, as its details, its file and nothing else

    @PostMapping(path = "/{uid}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<SkuImageResponse> uploadImage(@PathVariable String uid,
                                                        @RequestPart("image") MultipartFile image) {
        return ResponseEntity.status(HttpStatus.CREATED).body(skuImageService.upload(uid, image));
    }

    @GetMapping("/{uid}/image")
    public ResponseEntity<SkuImageResponse> getImage(@PathVariable String uid) {
        return ResponseEntity.ok(skuImageService.getBySkuUid(uid));
    }

    /**
     * The picture itself, as WebP bytes. Shown inline, so the frontend can point an image tag at
     * it once it has added the token.
     */
    @GetMapping("/{uid}/image/file")
    public ResponseEntity<byte[]> getImageFile(@PathVariable String uid) {
        SkuImageService.ImageFile file = skuImageService.download(uid);
        return ResponseEntity.ok()
                .contentType(MediaType.valueOf("image/webp"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(file.fileName()).build().toString())
                .body(file.bytes());
    }

    @DeleteMapping("/{uid}/image")
    public ResponseEntity<MessageResponse> deleteImage(@PathVariable String uid) {
        skuImageService.delete(uid);
        return ResponseEntity.ok(
                MessageResponse.of(HttpStatus.OK.value(), "SKU image deleted successfully for uid: " + uid));
    }

    // the production stages of a SKU live under it; they have no resource of their own

    @GetMapping("/{uid}/pstages")
    public ResponseEntity<List<SkuPstageResponse>> getPstages(@PathVariable String uid) {
        return ResponseEntity.ok(skuMasterService.getPstages(uid));
    }

    @PostMapping("/{uid}/pstages")
    public ResponseEntity<SKUMasterResponse> addPstage(@PathVariable String uid,
                                                       @Valid @RequestBody SkuPstageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(skuMasterService.addPstage(uid, request));
    }

    @PatchMapping("/{uid}/pstages/{stageUid}")
    public ResponseEntity<SKUMasterResponse> updatePstage(@PathVariable String uid,
                                                          @PathVariable String stageUid,
                                                          @Valid @RequestBody SkuPstageUpdateRequest request) {
        return ResponseEntity.ok(skuMasterService.updatePstage(uid, stageUid, request));
    }

    @DeleteMapping("/{uid}/pstages/{stageUid}")
    public ResponseEntity<MessageResponse> deletePstage(@PathVariable String uid, @PathVariable String stageUid) {
        skuMasterService.deletePstage(uid, stageUid);
        return ResponseEntity.ok(
                MessageResponse.of(HttpStatus.OK.value(), "SKU stage deleted successfully with uid: " + stageUid));
    }
}
