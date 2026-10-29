package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.ItemTypeMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.ItemTypeMasterMapper;
import D.A.P.ERP.payload.request.ItemTypeMasterRequest;
import D.A.P.ERP.payload.response.ItemTypeMasterResponse;
import D.A.P.ERP.repo.ItemTypeMasterRepository;
import D.A.P.ERP.repo.SKUMasterRepository;
import D.A.P.ERP.repo.SubItemMasterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ItemTypeMasterService extends BaseService {

    private static final String RESOURCE = "Item type";

    private final ItemTypeMasterRepository itemTypeMasterRepository;
    private final SKUMasterRepository skuMasterRepository;
    private final SubItemMasterRepository subItemMasterRepository;
    private final ItemTypeMasterMapper itemTypeMasterMapper;
    private final AuditService auditService;

    @Transactional
    public ItemTypeMasterResponse create(ItemTypeMasterRequest request) {
        String name = normalize(request.itemTypeName());
        validateUniqueName(name);

        ItemTypeMaster entity = new ItemTypeMaster();
        entity.setItemTypeName(name);

        ItemTypeMaster saved = itemTypeMasterRepository.save(entity);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getItemTypeName());
        log.info("Item type created: uid={}, itemTypeName={}", saved.getUid(), saved.getItemTypeName());

        return itemTypeMasterMapper.toResponse(saved);
    }

    public ItemTypeMasterResponse getByUid(String uid) {
        ItemTypeMaster entity = findByUid(uid);
        log.info("Item type fetched: uid={}", uid);

        return itemTypeMasterMapper.toResponse(entity);
    }

    public List<ItemTypeMasterResponse> getAll() {
        List<ItemTypeMaster> all = itemTypeMasterRepository.findAll();
        log.info("All item types fetched: count={}", all.size());

        return itemTypeMasterMapper.toResponseList(all);
    }

    @Transactional
    public ItemTypeMasterResponse updateByUid(String uid, ItemTypeMasterRequest request) {
        ItemTypeMaster entity = findByUid(uid);

        String oldName = entity.getItemTypeName();
        String newName = normalize(request.itemTypeName());
        if (newName.equals(oldName)) {
            return itemTypeMasterMapper.toResponse(entity);
        }
        // a rename that only changes case still belongs to this row, so it is not a duplicate
        if (!newName.equalsIgnoreCase(oldName)) {
            validateUniqueName(newName);
        }

        entity.setItemTypeName(newName);
        auditService.recordUpdate(RESOURCE, uid, newName, List.of(new AuditChange("itemTypeName", oldName, newName)));

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        ItemTypeMaster updated = itemTypeMasterRepository.saveAndFlush(entity);
        log.info("Item type updated: uid={}, itemTypeName {} -> {}", uid, oldName, newName);

        return itemTypeMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        ItemTypeMaster entity = findByUid(uid);
        if (skuMasterRepository.existsByItemType(entity)) {
            throw new BadRequestException("Cannot delete item type " + entity.getItemTypeName() + " because SKUs use it");
        }
        if (subItemMasterRepository.existsByItemType(entity)) {
            throw new BadRequestException("Cannot delete item type " + entity.getItemTypeName()
                    + " because sub items use it");
        }

        auditService.recordDelete(RESOURCE, uid, entity.getItemTypeName());
        itemTypeMasterRepository.delete(entity);
        log.info("Item type deleted: uid={}, itemTypeName={}", uid, entity.getItemTypeName());
    }

    private ItemTypeMaster findByUid(String uid) {
        return itemTypeMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private void validateUniqueName(String name) {
        if (itemTypeMasterRepository.existsByItemTypeNameIgnoreCase(name)) {
            throw new DuplicateResourceException(RESOURCE, "itemTypeName", name);
        }
    }

    // "  hand   loom " -> "hand loom"
    private static String normalize(String name) {
        return name.trim().replaceAll("\s+", " ");
    }
}
