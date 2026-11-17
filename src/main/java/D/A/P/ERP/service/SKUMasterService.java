package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.BuyerMaster;
import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.ItemTypeMaster;
import D.A.P.ERP.entity.LoomTypeMaster;
import D.A.P.ERP.entity.PStageMaster;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.ShapeMaster;
import D.A.P.ERP.entity.SkuPstage;
import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.SKUMasterMapper;
import D.A.P.ERP.payload.request.SKUMasterCreateRequest;
import D.A.P.ERP.payload.request.SkuPstageRequest;
import D.A.P.ERP.payload.request.SkuPstageUpdateRequest;
import D.A.P.ERP.payload.request.SKUMasterUpdateRequest;
import D.A.P.ERP.payload.response.SKUMasterResponse;
import D.A.P.ERP.payload.response.SkuPstageResponse;
import D.A.P.ERP.repo.BuyerMasterRepository;
import D.A.P.ERP.repo.ColourMasterRepository;
import D.A.P.ERP.repo.ItemTypeMasterRepository;
import D.A.P.ERP.repo.LoomTypeMasterRepository;
import D.A.P.ERP.repo.PStageMasterRepository;
import D.A.P.ERP.repo.BomRepository;
import D.A.P.ERP.repo.ProductionOrderRepository;
import D.A.P.ERP.repo.OrderedItemRepository;
import D.A.P.ERP.repo.SKUMasterRepository;
import D.A.P.ERP.repo.ShapeMasterRepository;
import D.A.P.ERP.repo.SizeMasterRepository;
import D.A.P.ERP.repo.UnitMasterRepository;
import D.A.P.ERP.utils.ChangeTracker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SKUMasterService extends BaseService {

    private static final String RESOURCE = "SKU";

    private final SKUMasterRepository skuMasterRepository;
    private final ItemTypeMasterRepository itemTypeMasterRepository;
    private final BuyerMasterRepository buyerMasterRepository;
    private final SizeMasterRepository sizeMasterRepository;
    private final ColourMasterRepository colourMasterRepository;
    private final LoomTypeMasterRepository loomTypeMasterRepository;
    private final ShapeMasterRepository shapeMasterRepository;
    private final UnitMasterRepository unitMasterRepository;
    private final PStageMasterRepository pstageMasterRepository;
    private final OrderedItemRepository orderedItemRepository;
    private final BomRepository bomRepository;
    private final ProductionOrderRepository productionOrderRepository;
    private final SKUMasterMapper skuMasterMapper;
    private final SkuImageService skuImageService;
    private final AuditService auditService;

    // annotated as well as the method it calls: a self call goes straight past the proxy, so
    // without this the class level readOnly = true would still be in force
    @Transactional
    public SKUMasterResponse create(SKUMasterCreateRequest request) {
        return create(request, null);
    }

    /**
     * Creates a SKU, with its picture when one was uploaded alongside it. Leaving the image out
     * is fine; it can be added later through {@code POST /api/v1/skus/{uid}/image}.
     */
    @Transactional
    public SKUMasterResponse create(SKUMasterCreateRequest request, MultipartFile image) {
        validateUniqueItemCode(request.itemCode());
        validateUniqueBarcodeNo(request.barcodeNo());

        SKUMaster sku = skuMasterMapper.toEntity(request);
        // a SKU is active unless it is explicitly created switched off
        sku.setStatus(!Boolean.FALSE.equals(request.status()));
        sku.setItemType(findOrNull(request.itemTypeUid(), this::findItemType));
        sku.setBuyer(findOrNull(request.buyerUid(), this::findBuyer));
        sku.setSize(findOrNull(request.sizeUid(), this::findSize));
        sku.setColour(findOrNull(request.colourUid(), this::findColour));
        sku.setLoomType(findOrNull(request.loomTypeUid(), this::findLoomType));
        sku.setShape(findOrNull(request.shapeUid(), this::findShape));
        sku.setUnit(findOrNull(request.unitUid(), this::findUnit));

        // saved first because the image is filed under the SKU's uid, which is set on insert
        SKUMaster saved = skuMasterRepository.save(sku);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getItemCode());
        if (image != null && !image.isEmpty()) {
            skuImageService.attach(saved, image);
        }
        log.info("SKU created: uid={}, itemCode={}, styleName={}, withImage={}", saved.getUid(),
                saved.getItemCode(), saved.getStyleName(), saved.getImage() != null);

        return skuMasterMapper.toResponse(saved);
    }

    public SKUMasterResponse getByUid(String uid) {
        SKUMaster sku = findByUid(uid);
        log.info("SKU fetched: uid={}", uid);

        return skuMasterMapper.toResponse(sku);
    }

    public List<SKUMasterResponse> getAll() {
        List<SKUMaster> skus = skuMasterRepository.findAll();
        log.info("All SKUs fetched: count={}", skus.size());

        return skuMasterMapper.toResponseList(skus);
    }

    @Transactional
    public SKUMasterResponse updateByUid(String uid, SKUMasterUpdateRequest request) {
        SKUMaster sku = findByUid(uid);
        List<AuditChange> changes = ChangeTracker.changes(request, sku);

        if (request.itemCode() != null && !request.itemCode().equalsIgnoreCase(sku.getItemCode())) {
            validateUniqueItemCode(request.itemCode());
        }
        // a change that only alters the case still belongs to this SKU, so it is no duplicate
        if (request.barcodeNo() != null && !request.barcodeNo().equalsIgnoreCase(sku.getBarcodeNo())) {
            validateUniqueBarcodeNo(request.barcodeNo());
        }
        // the mapper leaves status alone, so it is set here; ChangeTracker already recorded it
        if (request.status() != null) {
            sku.setStatus(request.status());
        }

        // the links are chosen by uid, so they are compared and swapped by hand
        applyLink("itemType", request.itemTypeUid(), sku.getItemType(),
                ItemTypeMaster::getUid, ItemTypeMaster::getItemTypeName,
                this::findItemType, sku::setItemType, changes);
        applyLink("buyer", request.buyerUid(), sku.getBuyer(), BuyerMaster::getUid,
                BuyerMaster::getBuyerName, this::findBuyer, sku::setBuyer, changes);
        applyLink("size", request.sizeUid(), sku.getSize(), SizeMaster::getUid,
                SizeMaster::getSizeName, this::findSize, sku::setSize, changes);
        applyLink("colour", request.colourUid(), sku.getColour(), ColourMaster::getUid,
                ColourMaster::getColourName, this::findColour, sku::setColour, changes);
        applyLink("loomType", request.loomTypeUid(), sku.getLoomType(), LoomTypeMaster::getUid,
                LoomTypeMaster::getLoomTypeName, this::findLoomType, sku::setLoomType, changes);
        applyLink("shape", request.shapeUid(), sku.getShape(), ShapeMaster::getUid,
                ShapeMaster::getShapeName, this::findShape, sku::setShape, changes);
        applyLink("unit", request.unitUid(), sku.getUnit(), UnitMaster::getUid,
                UnitMaster::getUnitName, this::findUnit, sku::setUnit, changes);

        skuMasterMapper.updateEntity(request, sku);
        auditService.recordUpdate(RESOURCE, uid, sku.getItemCode(), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        SKUMaster updated = skuMasterRepository.saveAndFlush(sku);
        log.info("SKU updated: uid={}, itemCode={}, changedFields={}", uid, updated.getItemCode(),
                ChangeTracker.fieldNames(changes));

        return skuMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        SKUMaster sku = findByUid(uid);
        if (orderedItemRepository.existsBySku(sku)) {
            throw new BadRequestException("Cannot delete SKU " + sku.getItemCode()
                    + " because SR orders have it on a line");
        }
        if (bomRepository.existsBySku(sku)) {
            throw new BadRequestException("Cannot delete SKU " + sku.getItemCode()
                    + " because it has a BOM");
        }
        // a production order can outlive the live SR line it was cut from - it is the approved
        // copy that one is checked against - so this is asked on its own rather than left to the
        // check above
        if (productionOrderRepository.existsBySku(sku)) {
            throw new BadRequestException("Cannot delete SKU " + sku.getItemCode()
                    + " because production orders have been cut for it");
        }

        auditService.recordDelete(RESOURCE, uid, sku.getItemCode());
        // the row goes with the SKU; the file has to be deleted by hand, once this commits
        skuImageService.deleteFileOf(sku);
        skuMasterRepository.delete(sku);
        log.info("SKU deleted: uid={}, itemCode={}", uid, sku.getItemCode());
    }

    /**
     * Every production stage of one SKU, in the order they run.
     */
    public List<SkuPstageResponse> getPstages(String skuUid) {
        SKUMaster sku = findByUid(skuUid);
        log.info("SKU stages fetched: skuUid={}, count={}", skuUid, sku.getPstages().size());

        return skuMasterMapper.toPstageResponseList(sku.getPstages());
    }

    /**
     * Adds one stage to a SKU. Nothing already on it is touched. Leaving the sequence out puts
     * the stage at the end.
     */
    @Transactional
    public SKUMasterResponse addPstage(String skuUid, SkuPstageRequest request) {
        SKUMaster sku = findByUid(skuUid);
        PStageMaster pstage = findPstage(request.pstageUid());
        validateStageNotAlreadyOn(sku, pstage, null);

        SkuPstage stage = new SkuPstage();
        stage.setPstage(pstage);
        stage.setSequence(request.sequence() != null ? request.sequence() : nextSequence(sku));
        sku.addPstage(stage);

        auditService.recordUpdate(RESOURCE, skuUid, sku.getItemCode(),
                List.of(new AuditChange("pstageAdded", null, describe(stage))));

        SKUMaster saved = skuMasterRepository.saveAndFlush(sku);
        log.info("SKU stage added: skuUid={}, pstage={}, sequence={}", skuUid, pstage.getPstageName(),
                stage.getSequence());

        return skuMasterMapper.toResponse(saved);
    }

    /**
     * Updates one stage of a SKU. Only the fields sent change, and only on that stage.
     */
    @Transactional
    public SKUMasterResponse updatePstage(String skuUid, String stageUid, SkuPstageUpdateRequest request) {
        SKUMaster sku = findByUid(skuUid);
        SkuPstage stage = findStage(sku, stageUid);
        List<AuditChange> changes = new java.util.ArrayList<>();

        if (request.pstageUid() != null && !request.pstageUid().equals(stage.getPstage().getUid())) {
            PStageMaster newPstage = findPstage(request.pstageUid());
            validateStageNotAlreadyOn(sku, newPstage, stage);
            changes.add(new AuditChange("pstage", stage.getPstage().getPstageName(), newPstage.getPstageName()));
            stage.setPstage(newPstage);
        }
        if (request.sequence() != null && !request.sequence().equals(stage.getSequence())) {
            changes.add(new AuditChange("sequence", stage.getSequence(), request.sequence()));
            stage.setSequence(request.sequence());
        }
        if (changes.isEmpty()) {
            return skuMasterMapper.toResponse(sku);
        }

        sku.sortPstages();

        List<AuditChange> labelled = changes.stream()
                .map(change -> new AuditChange(stage.getPstage().getPstageName() + "." + change.getFieldName(),
                        change.getOldValue(), change.getNewValue()))
                .toList();
        auditService.recordUpdate(RESOURCE, skuUid, sku.getItemCode(), labelled);

        SKUMaster saved = skuMasterRepository.saveAndFlush(sku);
        log.info("SKU stage updated: skuUid={}, stageUid={}", skuUid, stageUid);

        return skuMasterMapper.toResponse(saved);
    }

    /**
     * Removes one stage from a SKU and leaves the rest alone.
     */
    @Transactional
    public void deletePstage(String skuUid, String stageUid) {
        SKUMaster sku = findByUid(skuUid);
        SkuPstage stage = findStage(sku, stageUid);

        auditService.recordUpdate(RESOURCE, skuUid, sku.getItemCode(),
                List.of(new AuditChange("pstageRemoved", describe(stage), null)));

        sku.removePstage(stage);
        skuMasterRepository.saveAndFlush(sku);
        log.info("SKU stage removed: skuUid={}, stageUid={}", skuUid, stageUid);
    }

    private static int nextSequence(SKUMaster sku) {
        return sku.getPstages().stream()
                .map(SkuPstage::getSequence)
                .filter(java.util.Objects::nonNull)
                .mapToInt(Integer::intValue)
                .max()
                .orElse(0) + 1;
    }

    // the unique index would catch this anyway, as a 409 with no explanation
    private void validateStageNotAlreadyOn(SKUMaster sku, PStageMaster pstage, SkuPstage ignoring) {
        boolean clash = sku.getPstages().stream()
                .filter(existing -> existing != ignoring)
                .anyMatch(existing -> existing.getPstage().getUid().equals(pstage.getUid()));
        if (clash) {
            throw new DuplicateResourceException(RESOURCE + " stage", "pstageName", pstage.getPstageName());
        }
    }

    private SkuPstage findStage(SKUMaster sku, String stageUid) {
        return sku.getPstages().stream()
                .filter(stage -> stageUid.equals(stage.getUid()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("SKU stage", "uid", stageUid));
    }

    private PStageMaster findPstage(String uid) {
        return pstageMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Production stage", "uid", uid));
    }

    // "Cutting (1)" - enough to recognise the stage in the audit trail
    private static String describe(SkuPstage stage) {
        return stage.getPstage().getPstageName() + " (" + stage.getSequence() + ")";
    }

    /**
     * Swaps one linked master for another when the request names a different uid, and records the
     * change under the readable name of each side.
     */
    private <T> void applyLink(String fieldName, String newUid, T current,
                               Function<T, String> uidOf, Function<T, String> nameOf,
                               Function<String, T> lookup, Consumer<T> setter, List<AuditChange> changes) {
        if (newUid == null || newUid.equals(current == null ? null : uidOf.apply(current))) {
            return;
        }
        T replacement = lookup.apply(newUid);
        changes.add(new AuditChange(fieldName, current == null ? null : nameOf.apply(current),
                nameOf.apply(replacement)));
        setter.accept(replacement);
    }

    private static <T> T findOrNull(String uid, Function<String, T> lookup) {
        return uid == null ? null : lookup.apply(uid);
    }

    private SKUMaster findByUid(String uid) {
        return skuMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private ItemTypeMaster findItemType(String uid) {
        return itemTypeMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Item type", "uid", uid));
    }

    private BuyerMaster findBuyer(String uid) {
        return buyerMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Buyer", "uid", uid));
    }

    private SizeMaster findSize(String uid) {
        return sizeMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Size", "uid", uid));
    }

    private ColourMaster findColour(String uid) {
        return colourMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Colour", "uid", uid));
    }

    private LoomTypeMaster findLoomType(String uid) {
        return loomTypeMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Loom type", "uid", uid));
    }

    private ShapeMaster findShape(String uid) {
        return shapeMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Shape", "uid", uid));
    }

    private UnitMaster findUnit(String uid) {
        return unitMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Unit", "uid", uid));
    }

    // a SKU may carry no barcode, and any number of them may leave it out
    private void validateUniqueBarcodeNo(String barcodeNo) {
        if (barcodeNo != null && skuMasterRepository.existsByBarcodeNoIgnoreCase(barcodeNo)) {
            throw new DuplicateResourceException(RESOURCE, "barcodeNo", barcodeNo);
        }
    }

    private void validateUniqueItemCode(String itemCode) {
        if (skuMasterRepository.existsByItemCodeIgnoreCase(itemCode)) {
            throw new DuplicateResourceException(RESOURCE, "itemCode", itemCode);
        }
    }
}
