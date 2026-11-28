package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.ItemTypeMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.ItemTypeMasterMapper;
import D.A.P.ERP.payload.request.ItemTypeMasterCreateRequest;
import D.A.P.ERP.payload.request.ItemTypeMasterUpdateRequest;
import D.A.P.ERP.payload.response.ItemTypeMasterResponse;
import D.A.P.ERP.repo.ItemMasterRepository;
import D.A.P.ERP.repo.ItemTypeMasterRepository;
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
public class ItemTypeMasterService extends BaseService {

    private static final String RESOURCE = "Item type";

    private final ItemTypeMasterRepository itemTypeRepository;
    private final ItemMasterRepository itemMasterRepository;
    private final ItemTypeMasterMapper itemTypeMapper;
    private final AuditService auditService;

    @Transactional
    public ItemTypeMasterResponse create(ItemTypeMasterCreateRequest request) {
        String itemTypeName = normalize(request.itemTypeName());
        validateUniqueItemTypeName(itemTypeName);

        ItemTypeMaster itemType = new ItemTypeMaster();
        itemType.setItemTypeName(itemTypeName);

        ItemTypeMaster saved = itemTypeRepository.save(itemType);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getItemTypeName());
        log.info("Item type created: uid={}, itemTypeName={}", saved.getUid(), saved.getItemTypeName());

        return itemTypeMapper.toResponse(saved);
    }

    public ItemTypeMasterResponse getByUid(String uid) {
        ItemTypeMaster itemType = findByUid(uid);
        log.info("Item type fetched: uid={}", uid);

        return itemTypeMapper.toResponse(itemType);
    }

    public List<ItemTypeMasterResponse> getAll() {
        List<ItemTypeMaster> itemTypes = itemTypeRepository.findAll();
        log.info("All item types fetched: count={}", itemTypes.size());

        return itemTypeMapper.toResponseList(itemTypes);
    }

    @Transactional
    public ItemTypeMasterResponse updateByUid(String uid, ItemTypeMasterUpdateRequest request) {
        ItemTypeMaster itemType = findByUid(uid);
        List<AuditChange> changes = new ArrayList<>();

        if (request.itemTypeName() != null) {
            String oldName = itemType.getItemTypeName();
            String newName = normalize(request.itemTypeName());
            if (!newName.equals(oldName)) {
                // a rename that only changes case still belongs to this row, so it is not a duplicate
                if (!newName.equalsIgnoreCase(oldName)) {
                    validateUniqueItemTypeName(newName);
                }
                changes.add(new AuditChange("itemTypeName", oldName, newName));
                itemType.setItemTypeName(newName);
            }
        }
        if (changes.isEmpty()) {
            return itemTypeMapper.toResponse(itemType);
        }

        auditService.recordUpdate(RESOURCE, uid, itemType.getItemTypeName(), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        ItemTypeMaster updated = itemTypeRepository.saveAndFlush(itemType);
        log.info("Item type updated: uid={}, itemTypeName={}, changedFields={}", uid, updated.getItemTypeName(),
                changes.stream().map(AuditChange::getFieldName).toList());

        return itemTypeMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        ItemTypeMaster itemType = findByUid(uid);
        if (itemMasterRepository.existsByItemType(itemType)) {
            throw new BadRequestException("Cannot delete item type " + itemType.getItemTypeName()
                    + " because items use it");
        }

        auditService.recordDelete(RESOURCE, uid, itemType.getItemTypeName());
        itemTypeRepository.delete(itemType);
        log.info("Item type deleted: uid={}, itemTypeName={}", uid, itemType.getItemTypeName());
    }

    /**
     * The item type with this uid, or a 404. Also how the item master resolves its link.
     */
    public ItemTypeMaster findByUid(String uid) {
        return itemTypeRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private void validateUniqueItemTypeName(String itemTypeName) {
        if (itemTypeRepository.existsByItemTypeNameIgnoreCase(itemTypeName)) {
            throw new DuplicateResourceException(RESOURCE, "itemTypeName", itemTypeName);
        }
    }

    // bulk: the single create / update / delete, row by row, in one transaction - all rows or none

    @Transactional
    public List<ItemTypeMasterResponse> createAll(List<ItemTypeMasterCreateRequest> rows) {
        // nothing unique may repeat inside the request; checked before anything is saved
        Bulk.requireNoRepeats(rows, Bulk.field("itemTypeName", ItemTypeMasterCreateRequest::itemTypeName));
        List<ItemTypeMasterResponse> saved = Bulk.create(rows, this::create);
        log.info("Item type bulk created: count={}", saved.size());
        return saved;
    }

    @Transactional
    public List<ItemTypeMasterResponse> updateAll(List<BulkUpdateItem<ItemTypeMasterUpdateRequest>> rows) {
        Bulk.requireNoRepeatsInUpdates(rows, Bulk.field("itemTypeName", ItemTypeMasterUpdateRequest::itemTypeName));
        List<ItemTypeMasterResponse> saved = Bulk.update(rows, this::updateByUid);
        log.info("Item type bulk updated: count={}", saved.size());
        return saved;
    }

    @Transactional
    public int deleteAll(List<String> uids) {
        int deleted = Bulk.delete(uids, this::deleteByUid);
        log.info("Item type bulk deleted: count={}", deleted);
        return deleted;
    }
}
