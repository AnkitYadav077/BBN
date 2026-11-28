package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.ColorMaster;
import D.A.P.ERP.entity.ItemMaster;
import D.A.P.ERP.entity.ItemTypeMaster;
import D.A.P.ERP.entity.QualityMaster;
import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.ItemMasterMapper;
import D.A.P.ERP.payload.request.ItemMasterCreateRequest;
import D.A.P.ERP.payload.request.ItemMasterUpdateRequest;
import D.A.P.ERP.payload.response.ItemMasterResponse;
import D.A.P.ERP.repo.ItemMasterRepository;
import D.A.P.ERP.repo.RentOrderItemRepository;
import D.A.P.ERP.repo.RentOrderRequestItemRepository;
import D.A.P.ERP.repo.StockRepository;
import D.A.P.ERP.payload.request.BulkUpdateItem;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ItemMasterService extends BaseService {

    private static final String RESOURCE = "Item";

    private final ItemMasterRepository itemRepository;
    private final RentOrderItemRepository rentOrderItemRepository;
    private final RentOrderRequestItemRepository rentOrderRequestItemRepository;
    private final StockRepository stockRepository;
    private final ItemTypeMasterService itemTypeMasterService;
    private final UnitMasterService unitMasterService;
    private final QualityMasterService qualityMasterService;
    private final SizeMasterService sizeMasterService;
    private final ColorMasterService colorMasterService;
    private final ItemMasterMapper itemMapper;
    private final AuditService auditService;

    @Transactional
    public ItemMasterResponse create(ItemMasterCreateRequest request) {
        String itemName = normalize(request.itemName());
        validateUniqueItemName(itemName);

        ItemMaster item = new ItemMaster();
        item.setItemName(itemName);
        item.setItemType(findOrNull(request.itemTypeUid(), itemTypeMasterService::findByUid));
        item.setUnit(findOrNull(request.unitUid(), unitMasterService::findByUid));
        item.setQuality(findOrNull(request.qualityUid(), qualityMasterService::findByUid));
        item.setSize(findOrNull(request.sizeUid(), sizeMasterService::findByUid));
        item.setColor(findOrNull(request.colorUid(), colorMasterService::findByUid));
        item.setDefaultRate(request.defaultRate());
        item.setUnitWeight(request.unitWeight());
        // an item is active unless it is explicitly created switched off
        item.setStatus(!Boolean.FALSE.equals(request.status()));

        ItemMaster saved = itemRepository.save(item);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getItemName());
        log.info("Item created: uid={}, itemName={}", saved.getUid(), saved.getItemName());

        return itemMapper.toResponse(saved);
    }

    public ItemMasterResponse getByUid(String uid) {
        ItemMaster item = findByUid(uid);
        log.info("Item fetched: uid={}", uid);

        return itemMapper.toResponse(item);
    }

    public List<ItemMasterResponse> getAll() {
        List<ItemMaster> items = itemRepository.findAll();
        log.info("All items fetched: count={}", items.size());

        return itemMapper.toResponseList(items);
    }

    @Transactional
    public ItemMasterResponse updateByUid(String uid, ItemMasterUpdateRequest request) {
        ItemMaster item = findByUid(uid);
        List<AuditChange> changes = new ArrayList<>();

        if (request.itemName() != null) {
            String oldName = item.getItemName();
            String newName = normalize(request.itemName());
            if (!newName.equals(oldName)) {
                // a rename that only changes case still belongs to this row, so it is not a duplicate
                if (!newName.equalsIgnoreCase(oldName)) {
                    validateUniqueItemName(newName);
                }
                changes.add(new AuditChange("itemName", oldName, newName));
                item.setItemName(newName);
            }
        }

        // the links are chosen by uid, so they are compared and swapped by hand
        applyLink("itemType", request.itemTypeUid(), item.getItemType(), ItemTypeMaster::getUid,
                ItemTypeMaster::getItemTypeName, itemTypeMasterService::findByUid, item::setItemType, changes);
        applyLink("unit", request.unitUid(), item.getUnit(), UnitMaster::getUid,
                UnitMaster::getUnitName, unitMasterService::findByUid, item::setUnit, changes);
        applyLink("quality", request.qualityUid(), item.getQuality(), QualityMaster::getUid,
                QualityMaster::getQualityName, qualityMasterService::findByUid, item::setQuality, changes);
        applyLink("size", request.sizeUid(), item.getSize(), SizeMaster::getUid,
                SizeMaster::getSizeName, sizeMasterService::findByUid, item::setSize, changes);
        applyLink("color", request.colorUid(), item.getColor(), ColorMaster::getUid,
                ColorMaster::getColorName, colorMasterService::findByUid, item::setColor, changes);

        applyValue("defaultRate", request.defaultRate(), item.getDefaultRate(), item::setDefaultRate, changes);
        applyValue("unitWeight", request.unitWeight(), item.getUnitWeight(), item::setUnitWeight, changes);
        applyValue("status", request.status(), item.isStatus(), item::setStatus, changes);
        if (changes.isEmpty()) {
            return itemMapper.toResponse(item);
        }

        auditService.recordUpdate(RESOURCE, uid, item.getItemName(), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        ItemMaster updated = itemRepository.saveAndFlush(item);
        log.info("Item updated: uid={}, itemName={}, changedFields={}", uid, updated.getItemName(),
                changes.stream().map(AuditChange::getFieldName).toList());

        return itemMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        ItemMaster item = findByUid(uid);
        if (stockRepository.existsByItem(item)) {
            throw new BadRequestException("Cannot delete item " + item.getItemName()
                    + " because it has stock; delete its stock first or switch it off instead");
        }
        if (rentOrderItemRepository.existsByItem(item) || rentOrderRequestItemRepository.existsByItem(item)) {
            throw new BadRequestException("Cannot delete item " + item.getItemName()
                    + " because rent orders or order requests have it; switch it off instead");
        }

        auditService.recordDelete(RESOURCE, uid, item.getItemName());
        itemRepository.delete(item);
        log.info("Item deleted: uid={}, itemName={}", uid, item.getItemName());
    }

    /**
     * The item with this uid, or a 404. Also how rent orders resolve their lines' item.
     */
    public ItemMaster findByUid(String uid) {
        return itemRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private void validateUniqueItemName(String itemName) {
        if (itemRepository.existsByItemNameIgnoreCase(itemName)) {
            throw new DuplicateResourceException(RESOURCE, "itemName", itemName);
        }
    }

    // bulk: the single create / update / delete, row by row, in one transaction - all rows or none

    @Transactional
    public List<ItemMasterResponse> createAll(List<ItemMasterCreateRequest> rows) {
        // nothing unique may repeat inside the request; checked before anything is saved
        Bulk.requireNoRepeats(rows, Bulk.field("itemName", ItemMasterCreateRequest::itemName));
        List<ItemMasterResponse> saved = Bulk.create(rows, this::create);
        log.info("Item bulk created: count={}", saved.size());
        return saved;
    }

    @Transactional
    public List<ItemMasterResponse> updateAll(List<BulkUpdateItem<ItemMasterUpdateRequest>> rows) {
        Bulk.requireNoRepeatsInUpdates(rows, Bulk.field("itemName", ItemMasterUpdateRequest::itemName));
        List<ItemMasterResponse> saved = Bulk.update(rows, this::updateByUid);
        log.info("Item bulk updated: count={}", saved.size());
        return saved;
    }

    @Transactional
    public int deleteAll(List<String> uids) {
        int deleted = Bulk.delete(uids, this::deleteByUid);
        log.info("Item bulk deleted: count={}", deleted);
        return deleted;
    }
}
