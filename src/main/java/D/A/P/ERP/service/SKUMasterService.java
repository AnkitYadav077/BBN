package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.BuyerMaster;
import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.ItemTypeMaster;
import D.A.P.ERP.entity.LoomTypeMaster;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.ShapeMaster;
import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.SKUMasterMapper;
import D.A.P.ERP.payload.request.SKUMasterCreateRequest;
import D.A.P.ERP.payload.request.SKUMasterUpdateRequest;
import D.A.P.ERP.payload.response.SKUMasterResponse;
import D.A.P.ERP.repo.BuyerMasterRepository;
import D.A.P.ERP.repo.ColourMasterRepository;
import D.A.P.ERP.repo.ItemTypeMasterRepository;
import D.A.P.ERP.repo.LoomTypeMasterRepository;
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
    private final OrderedItemRepository orderedItemRepository;
    private final SKUMasterMapper skuMasterMapper;
    private final AuditService auditService;

    @Transactional
    public SKUMasterResponse create(SKUMasterCreateRequest request) {
        validateUniqueItemCode(request.itemCode());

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

        SKUMaster saved = skuMasterRepository.save(sku);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getItemCode());
        log.info("SKU created: uid={}, itemCode={}, styleName={}", saved.getUid(), saved.getItemCode(),
                saved.getStyleName());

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
        // the mapper leaves status alone, so it is set here; ChangeTracker already recorded it
        if (request.status() != null) {
            sku.setStatus(request.status());
        }

        // the links are chosen by uid, so they are compared and swapped by hand
        applyLink("itemType", request.itemTypeUid(), sku.getItemType(), ItemTypeMaster::getUid,
                ItemTypeMaster::getItemTypeName, this::findItemType, sku::setItemType, changes);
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

        auditService.recordDelete(RESOURCE, uid, sku.getItemCode());
        skuMasterRepository.delete(sku);
        log.info("SKU deleted: uid={}, itemCode={}", uid, sku.getItemCode());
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

    private void validateUniqueItemCode(String itemCode) {
        if (skuMasterRepository.existsByItemCodeIgnoreCase(itemCode)) {
            throw new DuplicateResourceException(RESOURCE, "itemCode", itemCode);
        }
    }
}
