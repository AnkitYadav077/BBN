package D.A.P.ERP.service;

import D.A.P.ERP.entity.AccessoriesMaster;
import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.Bom;
import D.A.P.ERP.entity.BomAccessory;
import D.A.P.ERP.entity.BomApprovedLine;
import D.A.P.ERP.entity.BomSubItem;
import D.A.P.ERP.entity.BomYarn;
import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.PStageMaster;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.SubItemMaster;
import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.entity.YarnMaster;
import D.A.P.ERP.entity.core.BaseEntity;
import D.A.P.ERP.enums.BomType;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.BomMapper;
import D.A.P.ERP.payload.request.BomAccessoryRequest;
import D.A.P.ERP.payload.request.BomAccessoryUpdateRequest;
import D.A.P.ERP.payload.request.BomCreateRequest;
import D.A.P.ERP.payload.request.BomSubItemRequest;
import D.A.P.ERP.payload.request.BomSubItemUpdateRequest;
import D.A.P.ERP.payload.request.BomUpdateRequest;
import D.A.P.ERP.payload.request.BomYarnRequest;
import D.A.P.ERP.payload.request.BomYarnUpdateRequest;
import D.A.P.ERP.payload.response.BomAccessoryResponse;
import D.A.P.ERP.payload.response.BomResponse;
import D.A.P.ERP.payload.response.BomSubItemResponse;
import D.A.P.ERP.payload.response.BomYarnResponse;
import D.A.P.ERP.repo.AccessoriesMasterRepository;
import D.A.P.ERP.repo.BomRepository;
import D.A.P.ERP.repo.OrderedItemRepository;
import D.A.P.ERP.repo.SROrderApprovedItemRepository;
import D.A.P.ERP.repo.ColourMasterRepository;
import D.A.P.ERP.repo.PStageMasterRepository;
import D.A.P.ERP.repo.SKUMasterRepository;
import D.A.P.ERP.repo.SubItemMasterRepository;
import D.A.P.ERP.repo.UnitMasterRepository;
import D.A.P.ERP.repo.YarnMasterRepository;
import D.A.P.ERP.utils.BomSnapshot;
import D.A.P.ERP.utils.ChangeTracker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

/**
 * Bills of material: the yarns, sub items and accessories that go into making a SKU.
 * <p>
 * A SKU may have one BOM of each type, A to D, so four at most. The cap needs no counting: the
 * database will not hold two rows with the same SKU and type, and there are only four types.
 * <p>
 * The three lists are independent. A BOM can be created with all three, with one, or with none
 * and filled in afterwards, and each line is added, changed and removed on its own.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BomService extends BaseService {

    private static final String RESOURCE = "BOM";

    private final BomRepository bomRepository;
    private final OrderedItemRepository orderedItemRepository;
    private final SROrderApprovedItemRepository srOrderApprovedItemRepository;
    private final SKUMasterRepository skuMasterRepository;
    private final YarnMasterRepository yarnMasterRepository;
    private final SubItemMasterRepository subItemMasterRepository;
    private final AccessoriesMasterRepository accessoriesMasterRepository;
    private final UnitMasterRepository unitMasterRepository;
    private final PStageMasterRepository pstageMasterRepository;
    private final ColourMasterRepository colourMasterRepository;
    private final BomMapper bomMapper;
    private final AuditService auditService;

    // ------------------------------------------------------------------ the BOM itself

    @Transactional
    public BomResponse create(BomCreateRequest request) {
        SKUMaster sku = findSku(request.skuUid());
        BomType type = parseType(request.type());
        validateTypeFree(sku, type, null);

        Bom bom = new Bom();
        bom.setSku(sku);
        bom.setType(type);
        bom.setRemarks(request.remarks());
        // a BOM starts unapproved whatever the caller says; approving is a separate step
        buildYarns(request.yarns()).forEach(bom::addYarn);
        buildSubItems(request.subItems()).forEach(bom::addSubItem);
        buildAccessories(request.accessories()).forEach(bom::addAccessory);

        Bom saved = bomRepository.save(bom);
        auditService.recordCreate(RESOURCE, saved.getUid(), describe(saved));
        log.info("BOM created: uid={}, sku={}, type={}, yarns={}, subItems={}, accessories={}",
                saved.getUid(), sku.getItemCode(), type, saved.getYarns().size(),
                saved.getSubItems().size(), saved.getAccessories().size());

        return bomMapper.toResponse(saved);
    }

    public BomResponse getByUid(String uid) {
        Bom bom = findByUid(uid);
        log.info("BOM fetched: uid={}", uid);

        return bomMapper.toResponse(bom);
    }

    public List<BomResponse> getAll() {
        List<Bom> all = bomRepository.findAll();
        log.info("All BOMs fetched: count={}", all.size());

        return bomMapper.toResponseList(all);
    }

    /**
     * Every BOM of one SKU - up to four, one per type.
     */
    public List<BomResponse> getBySkuUid(String skuUid) {
        findSku(skuUid);
        List<Bom> boms = bomRepository.findBySkuUid(skuUid);
        log.info("BOMs fetched by SKU: skuUid={}, count={}", skuUid, boms.size());

        return bomMapper.toResponseList(boms);
    }

    /**
     * The BOMs an admin has approved, or the ones still waiting.
     */
    public List<BomResponse> getByStatus(boolean status) {
        List<Bom> boms = bomRepository.findByStatus(status);
        log.info("BOMs fetched by status: status={}, count={}", status, boms.size());

        return bomMapper.toResponseList(boms);
    }

    /**
     * Marks a BOM approved. Approving one that is already approved changes nothing and writes no
     * audit entry, so the button can be pressed twice without leaving a confusing trail.
     */
    @Transactional
    public BomResponse approve(String uid) {
        Bom bom = findByUid(uid);
        if (bom.isStatus()) {
            // Approving an approved BOM is otherwise a no-op, and stays one - but the pin runs
            // first, so pressing the button again is the way to settle lines that were waiting
            // for a BOM made before this existed. It writes nothing when there is nothing to
            // write.
            BomResponse already = bomMapper.toResponse(bom);
            pinWhereThereIsNoChoice(bom.getSku(), bom.getType());
            return already;
        }

        bom.setStatus(true);
        // what is approved is what the live lines say right now; the copy is what material
        // requirements will read until the next approval
        bom.replaceApprovedLines(BomSnapshot.of(bom));
        auditService.recordUpdate(RESOURCE, uid, describe(bom),
                List.of(new AuditChange("status", false, true)));

        Bom saved = bomRepository.saveAndFlush(bom);
        log.info("BOM approved: uid={}, sku={}, type={}", uid, saved.getSku().getItemCode(),
                saved.getType());

        // mapped before the pin, because the pin clears the persistence context under it
        BomResponse response = bomMapper.toResponse(saved);
        pinWhereThereIsNoChoice(saved.getSku(), saved.getType());

        return response;
    }

    /**
     * Puts this BOM onto the order lines for its SKU that have none - but only when it is the
     * SKU's only BOM.
     * <p>
     * The order of events this exists for is the ordinary one: somebody makes a SKU, puts it on
     * an order, approves the order, and <em>then</em> works out how the thing is made. The line
     * was approved before any BOM existed, so it has no type, and until now somebody had to go
     * back into the order and say "type A" - which, because changing a BOM type is a real
     * change, sent the whole order back for approval. Two pieces of work to record a fact with
     * no alternative.
     * <p>
     * It runs on <strong>approval</strong> and not on creation. A BOM nobody has signed off
     * decides nothing - material requirements do not read it either - and a draft that is
     * deleted and remade as another letter would otherwise leave lines pointing at a type that
     * no longer exists.
     * <p>
     * Only when there is exactly one. A SKU with an A and a B is a genuine choice and guessing
     * at it is how an order gets made to the wrong recipe - so those lines stay null and wait
     * for a person, which is what {@code availableTypes} on the BOM view is for.
     * <p>
     * Both the live lines and the approved copies are filled. Writing to an approved copy is
     * normally forbidden; the note on
     * {@link D.A.P.ERP.repo.SROrderApprovedItemRepository#pinBomType} says why this one does not
     * break the rule it bends.
     */
    private void pinWhereThereIsNoChoice(SKUMaster sku, BomType type) {
        if (bomRepository.countBySku(sku) != 1) {
            return;
        }
        int lines = orderedItemRepository.pinBomType(sku, type);
        int approved = srOrderApprovedItemRepository.pinBomType(sku, type);
        if (lines > 0 || approved > 0) {
            log.info("BOM type pinned to order lines with none: sku={}, type={}, lines={},"
                    + " approvedCopies={}", sku.getItemCode(), type, lines, approved);
        }
    }

    /**
     * Changes the BOM's own fields. The SKU stays as it is, and the lists are not touched here.
     */
    @Transactional
    public BomResponse updateByUid(String uid, BomUpdateRequest request) {
        Bom bom = findByUid(uid);
        List<AuditChange> changes = new ArrayList<>();

        if (request.type() != null) {
            BomType newType = parseType(request.type());
            if (newType != bom.getType()) {
                validateTypeFree(bom.getSku(), newType, uid);
                changes.add(new AuditChange("type", bom.getType(), newType));
                bom.setType(newType);
                needsApproval(bom, changes);
            }
        }
        if (request.remarks() != null && !request.remarks().equals(bom.getRemarks())) {
            changes.add(new AuditChange("remarks", bom.getRemarks(), request.remarks()));
            bom.setRemarks(request.remarks());
        }
        if (request.status() != null && request.status() != bom.isStatus()) {
            changes.add(new AuditChange("status", bom.isStatus(), request.status()));
            bom.setStatus(request.status());
        }
        if (changes.isEmpty()) {
            return bomMapper.toResponse(bom);
        }
        auditService.recordUpdate(RESOURCE, uid, describe(bom), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        Bom updated = bomRepository.saveAndFlush(bom);
        log.info("BOM updated: uid={}, changedFields={}", uid, ChangeTracker.fieldNames(changes));

        return bomMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        Bom bom = findByUid(uid);

        auditService.recordDelete(RESOURCE, uid, describe(bom));
        bomRepository.delete(bom);
        log.info("BOM deleted: uid={}, sku={}, type={}", uid, bom.getSku().getItemCode(), bom.getType());
    }

    // ------------------------------------------------------------------ yarn lines

    public List<BomYarnResponse> getYarns(String bomUid) {
        Bom bom = findByUid(bomUid);
        log.info("BOM yarn lines fetched: bomUid={}, count={}", bomUid, bom.getYarns().size());

        return bomMapper.toYarnResponseList(bom.getYarns());
    }

    @Transactional
    public BomResponse addYarn(String bomUid, BomYarnRequest request) {
        Bom bom = findByUid(bomUid);
        BomYarn line = buildYarn(request);
        bom.addYarn(line);

        List<AuditChange> changes = new ArrayList<>(
                List.of(new AuditChange("yarnAdded", null, describeYarn(line))));
        needsApproval(bom, changes);
        auditService.recordUpdate(RESOURCE, bomUid, describe(bom), changes);

        Bom saved = bomRepository.saveAndFlush(bom);
        log.info("BOM yarn line added: bomUid={}, yarn={}, qty={}", bomUid,
                line.getYarn().getYarnName(), line.getQty());

        return bomMapper.toResponse(saved);
    }

    @Transactional
    public BomResponse updateYarn(String bomUid, String lineUid, BomYarnUpdateRequest request) {
        Bom bom = findByUid(bomUid);
        BomYarn line = bom.getYarns().stream()
                .filter(l -> lineUid.equals(l.getUid()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("BOM yarn line", "uid", lineUid));
        List<AuditChange> changes = new ArrayList<>();

        if (request.yarnUid() != null) {
            YarnMaster yarn = findYarn(request.yarnUid());
            trackLink("yarn", line.getYarn(), yarn, YarnMaster::getYarnName, changes);
            line.setYarn(yarn);
        }
        if (request.qty() != null && request.qty().compareTo(line.getQty()) != 0) {
            changes.add(new AuditChange("qty", line.getQty(), request.qty()));
            line.setQty(request.qty());
        }
        if (request.waste() != null && request.waste().compareTo(nullToZero(line.getWaste())) != 0) {
            changes.add(new AuditChange("waste", line.getWaste(), request.waste()));
            line.setWaste(request.waste());
        }
        if (request.unitUid() != null) {
            UnitMaster unit = findUnit(request.unitUid());
            trackLink("unit", line.getUnit(), unit, UnitMaster::getUnitName, changes);
            line.setUnit(unit);
        }
        if (request.pstageUid() != null) {
            PStageMaster pstage = findPstage(request.pstageUid());
            trackLink("pstage", line.getPstage(), pstage, PStageMaster::getPstageName, changes);
            line.setPstage(pstage);
        }
        if (request.colourUid() != null) {
            ColourMaster colour = findColour(request.colourUid());
            trackLink("colour", line.getColour(), colour, ColourMaster::getColourName, changes);
            line.setColour(colour);
        }
        if (request.isDyeing() != null && request.isDyeing() != line.isDyeing()) {
            changes.add(new AuditChange("isDyeing", line.isDyeing(), request.isDyeing()));
            line.setDyeing(request.isDyeing());
        }
        if (request.isConing() != null && request.isConing() != line.isConing()) {
            changes.add(new AuditChange("isConing", line.isConing(), request.isConing()));
            line.setConing(request.isConing());
        }
        if (changes.isEmpty()) {
            return bomMapper.toResponse(bom);
        }
        List<AuditChange> entries = new ArrayList<>(label(changes, describeYarn(line)));
        needsApproval(bom, entries);
        auditService.recordUpdate(RESOURCE, bomUid, describe(bom), entries);

        Bom saved = bomRepository.saveAndFlush(bom);
        log.info("BOM yarn line updated: bomUid={}, lineUid={}, changedFields={}", bomUid, lineUid,
                ChangeTracker.fieldNames(changes));

        return bomMapper.toResponse(saved);
    }

    @Transactional
    public void deleteYarn(String bomUid, String lineUid) {
        Bom bom = findByUid(bomUid);
        BomYarn line = bom.getYarns().stream()
                .filter(l -> lineUid.equals(l.getUid()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("BOM yarn line", "uid", lineUid));

        List<AuditChange> changes = new ArrayList<>(
                List.of(new AuditChange("yarnRemoved", describeYarn(line), null)));
        needsApproval(bom, changes);
        auditService.recordUpdate(RESOURCE, bomUid, describe(bom), changes);

        bom.removeYarn(line);
        bomRepository.saveAndFlush(bom);
        log.info("BOM yarn line removed: bomUid={}, lineUid={}", bomUid, lineUid);
    }

    // ------------------------------------------------------------------ sub item lines

    public List<BomSubItemResponse> getSubItems(String bomUid) {
        Bom bom = findByUid(bomUid);
        log.info("BOM sub item lines fetched: bomUid={}, count={}", bomUid, bom.getSubItems().size());

        return bomMapper.toSubItemResponseList(bom.getSubItems());
    }

    @Transactional
    public BomResponse addSubItem(String bomUid, BomSubItemRequest request) {
        Bom bom = findByUid(bomUid);
        BomSubItem line = buildSubItem(request);
        bom.addSubItem(line);

        List<AuditChange> changes = new ArrayList<>(
                List.of(new AuditChange("subItemAdded", null, describeSubItem(line))));
        needsApproval(bom, changes);
        auditService.recordUpdate(RESOURCE, bomUid, describe(bom), changes);

        Bom saved = bomRepository.saveAndFlush(bom);
        log.info("BOM sub item line added: bomUid={}, subItem={}, qty={}", bomUid,
                line.getSubItem().getItemName(), line.getQty());

        return bomMapper.toResponse(saved);
    }

    @Transactional
    public BomResponse updateSubItem(String bomUid, String lineUid, BomSubItemUpdateRequest request) {
        Bom bom = findByUid(bomUid);
        BomSubItem line = bom.getSubItems().stream()
                .filter(l -> lineUid.equals(l.getUid()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("BOM sub item line", "uid", lineUid));
        List<AuditChange> changes = new ArrayList<>();

        if (request.subItemUid() != null) {
            SubItemMaster subItem = findSubItem(request.subItemUid());
            trackLink("subItem", line.getSubItem(), subItem, SubItemMaster::getItemName, changes);
            line.setSubItem(subItem);
        }
        if (request.qty() != null && request.qty().compareTo(line.getQty()) != 0) {
            changes.add(new AuditChange("qty", line.getQty(), request.qty()));
            line.setQty(request.qty());
        }
        if (request.waste() != null && request.waste().compareTo(nullToZero(line.getWaste())) != 0) {
            changes.add(new AuditChange("waste", line.getWaste(), request.waste()));
            line.setWaste(request.waste());
        }
        if (request.unitUid() != null) {
            UnitMaster unit = findUnit(request.unitUid());
            trackLink("unit", line.getUnit(), unit, UnitMaster::getUnitName, changes);
            line.setUnit(unit);
        }
        if (request.pstageUid() != null) {
            PStageMaster pstage = findPstage(request.pstageUid());
            trackLink("pstage", line.getPstage(), pstage, PStageMaster::getPstageName, changes);
            line.setPstage(pstage);
        }
        if (changes.isEmpty()) {
            return bomMapper.toResponse(bom);
        }
        List<AuditChange> entries = new ArrayList<>(label(changes, describeSubItem(line)));
        needsApproval(bom, entries);
        auditService.recordUpdate(RESOURCE, bomUid, describe(bom), entries);

        Bom saved = bomRepository.saveAndFlush(bom);
        log.info("BOM sub item line updated: bomUid={}, lineUid={}, changedFields={}", bomUid, lineUid,
                ChangeTracker.fieldNames(changes));

        return bomMapper.toResponse(saved);
    }

    @Transactional
    public void deleteSubItem(String bomUid, String lineUid) {
        Bom bom = findByUid(bomUid);
        BomSubItem line = bom.getSubItems().stream()
                .filter(l -> lineUid.equals(l.getUid()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("BOM sub item line", "uid", lineUid));

        List<AuditChange> changes = new ArrayList<>(
                List.of(new AuditChange("subItemRemoved", describeSubItem(line), null)));
        needsApproval(bom, changes);
        auditService.recordUpdate(RESOURCE, bomUid, describe(bom), changes);

        bom.removeSubItem(line);
        bomRepository.saveAndFlush(bom);
        log.info("BOM sub item line removed: bomUid={}, lineUid={}", bomUid, lineUid);
    }

    // ------------------------------------------------------------------ accessory lines

    public List<BomAccessoryResponse> getAccessories(String bomUid) {
        Bom bom = findByUid(bomUid);
        log.info("BOM accessory lines fetched: bomUid={}, count={}", bomUid, bom.getAccessories().size());

        return bomMapper.toAccessoryResponseList(bom.getAccessories());
    }

    @Transactional
    public BomResponse addAccessory(String bomUid, BomAccessoryRequest request) {
        Bom bom = findByUid(bomUid);
        BomAccessory line = buildAccessory(request);
        bom.addAccessory(line);

        List<AuditChange> changes = new ArrayList<>(
                List.of(new AuditChange("accessoryAdded", null, describeAccessory(line))));
        needsApproval(bom, changes);
        auditService.recordUpdate(RESOURCE, bomUid, describe(bom), changes);

        Bom saved = bomRepository.saveAndFlush(bom);
        log.info("BOM accessory line added: bomUid={}, accessory={}, qty={}", bomUid,
                line.getAccessories().getAccessoriesName(), line.getQty());

        return bomMapper.toResponse(saved);
    }

    @Transactional
    public BomResponse updateAccessory(String bomUid, String lineUid, BomAccessoryUpdateRequest request) {
        Bom bom = findByUid(bomUid);
        BomAccessory line = bom.getAccessories().stream()
                .filter(l -> lineUid.equals(l.getUid()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("BOM accessory line", "uid", lineUid));
        List<AuditChange> changes = new ArrayList<>();

        if (request.accessoriesUid() != null) {
            AccessoriesMaster accessories = findAccessory(request.accessoriesUid());
            trackLink("accessories", line.getAccessories(), accessories,
                    AccessoriesMaster::getAccessoriesName, changes);
            line.setAccessories(accessories);
        }
        if (request.qty() != null && request.qty().compareTo(line.getQty()) != 0) {
            changes.add(new AuditChange("qty", line.getQty(), request.qty()));
            line.setQty(request.qty());
        }
        if (request.waste() != null && request.waste().compareTo(nullToZero(line.getWaste())) != 0) {
            changes.add(new AuditChange("waste", line.getWaste(), request.waste()));
            line.setWaste(request.waste());
        }
        if (request.unitUid() != null) {
            UnitMaster unit = findUnit(request.unitUid());
            trackLink("unit", line.getUnit(), unit, UnitMaster::getUnitName, changes);
            line.setUnit(unit);
        }
        if (request.pstageUid() != null) {
            PStageMaster pstage = findPstage(request.pstageUid());
            trackLink("pstage", line.getPstage(), pstage, PStageMaster::getPstageName, changes);
            line.setPstage(pstage);
        }
        if (changes.isEmpty()) {
            return bomMapper.toResponse(bom);
        }
        List<AuditChange> entries = new ArrayList<>(label(changes, describeAccessory(line)));
        needsApproval(bom, entries);
        auditService.recordUpdate(RESOURCE, bomUid, describe(bom), entries);

        Bom saved = bomRepository.saveAndFlush(bom);
        log.info("BOM accessory line updated: bomUid={}, lineUid={}, changedFields={}", bomUid, lineUid,
                ChangeTracker.fieldNames(changes));

        return bomMapper.toResponse(saved);
    }

    @Transactional
    public void deleteAccessory(String bomUid, String lineUid) {
        Bom bom = findByUid(bomUid);
        BomAccessory line = bom.getAccessories().stream()
                .filter(l -> lineUid.equals(l.getUid()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("BOM accessory line", "uid", lineUid));

        List<AuditChange> changes = new ArrayList<>(
                List.of(new AuditChange("accessoryRemoved", describeAccessory(line), null)));
        needsApproval(bom, changes);
        auditService.recordUpdate(RESOURCE, bomUid, describe(bom), changes);

        bom.removeAccessory(line);
        bomRepository.saveAndFlush(bom);
        log.info("BOM accessory line removed: bomUid={}, lineUid={}", bomUid, lineUid);
    }

    // ------------------------------------------------------------------ building lines

    private List<BomYarn> buildYarns(List<BomYarnRequest> requests) {
        return requests == null ? List.of() : requests.stream().map(this::buildYarn).toList();
    }

    private BomYarn buildYarn(BomYarnRequest request) {
        BomYarn line = new BomYarn();
        line.setYarn(findYarn(request.yarnUid()));
        line.setQty(request.qty());
        line.setWaste(request.waste());
        line.setUnit(request.unitUid() == null ? null : findUnit(request.unitUid()));
        line.setPstage(request.pstageUid() == null ? null : findPstage(request.pstageUid()));
        line.setColour(request.colourUid() == null ? null : findColour(request.colourUid()));
        line.setDyeing(Boolean.TRUE.equals(request.isDyeing()));
        line.setConing(Boolean.TRUE.equals(request.isConing()));
        return line;
    }

    private List<BomSubItem> buildSubItems(List<BomSubItemRequest> requests) {
        return requests == null ? List.of() : requests.stream().map(this::buildSubItem).toList();
    }

    private BomSubItem buildSubItem(BomSubItemRequest request) {
        BomSubItem line = new BomSubItem();
        line.setSubItem(findSubItem(request.subItemUid()));
        line.setQty(request.qty());
        line.setWaste(request.waste());
        line.setUnit(request.unitUid() == null ? null : findUnit(request.unitUid()));
        line.setPstage(request.pstageUid() == null ? null : findPstage(request.pstageUid()));
        return line;
    }

    private List<BomAccessory> buildAccessories(List<BomAccessoryRequest> requests) {
        return requests == null ? List.of() : requests.stream().map(this::buildAccessory).toList();
    }

    private BomAccessory buildAccessory(BomAccessoryRequest request) {
        BomAccessory line = new BomAccessory();
        line.setAccessories(findAccessory(request.accessoriesUid()));
        line.setQty(request.qty());
        line.setWaste(request.waste());
        line.setUnit(request.unitUid() == null ? null : findUnit(request.unitUid()));
        line.setPstage(request.pstageUid() == null ? null : findPstage(request.pstageUid()));
        return line;
    }

    // ------------------------------------------------------------------ lookups and helpers

    private Bom findByUid(String uid) {
        return bomRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private SKUMaster findSku(String uid) {
        return skuMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("SKU", "uid", uid));
    }

    private YarnMaster findYarn(String uid) {
        return yarnMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Yarn", "uid", uid));
    }

    private SubItemMaster findSubItem(String uid) {
        return subItemMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Sub item", "uid", uid));
    }

    private AccessoriesMaster findAccessory(String uid) {
        return accessoriesMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Accessory", "uid", uid));
    }

    private UnitMaster findUnit(String uid) {
        return unitMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Unit", "uid", uid));
    }

    private PStageMaster findPstage(String uid) {
        return pstageMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Production stage", "uid", uid));
    }

    private ColourMaster findColour(String uid) {
        return colourMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Colour", "uid", uid));
    }

    /**
     * A SKU may hold one BOM of each type. The unique index would catch a second one anyway, as
     * a 409 with nothing to explain it, so it is said plainly here instead.
     */
    private void validateTypeFree(SKUMaster sku, BomType type, String excludeUid) {
        boolean taken = bomRepository.findBySkuUid(sku.getUid()).stream()
                .filter(other -> !other.getUid().equals(excludeUid))
                .anyMatch(other -> other.getType() == type);
        if (taken) {
            throw new DuplicateResourceException(RESOURCE, "sku + type",
                    sku.getItemCode() + " / " + type);
        }
    }

    // "A" and "a" both mean type A
    private static BomType parseType(String type) {
        try {
            return BomType.valueOf(type.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("type must be one of A, B, C or D");
        }
    }

    /**
     * Puts the line in front of each change, so an audit entry says which of a BOM's lines moved
     * rather than just that something called qty did.
     */
    private static List<AuditChange> label(List<AuditChange> changes, String line) {
        return changes.stream()
                .map(c -> new AuditChange(line + "." + c.getFieldName(), c.getOldValue(), c.getNewValue()))
                .toList();
    }

    /**
     * Sends the BOM back for approval. Anything that changes what it is made of has to be looked
     * at again, and until it is, material requirements go on reading the last approved copy.
     * <p>
     * Remarks are left out of this on purpose: a note about a BOM does not change the BOM.
     */
    private static void needsApproval(Bom bom, List<AuditChange> changes) {
        if (bom.isStatus()) {
            changes.add(new AuditChange("status", true, false));
            bom.setStatus(false);
        }
    }

    private static <T extends BaseEntity> void trackLink(
            String field, T current, T replacement, Function<T, String> nameOf, List<AuditChange> changes) {
        String currentUid = current == null ? null : current.getUid();
        String replacementUid = replacement == null ? null : replacement.getUid();
        if (!Objects.equals(currentUid, replacementUid)) {
            changes.add(new AuditChange(field, name(current, nameOf), name(replacement, nameOf)));
        }
    }

    private static <T> String name(T link, Function<T, String> nameOf) {
        return link == null ? "-" : nameOf.apply(link);
    }

    // "SKU-1001 / A" - enough to know which BOM an audit entry belongs to
    private static String describe(Bom bom) {
        return bom.getSku().getItemCode() + " / " + bom.getType();
    }

    private static String describeYarn(BomYarn line) {
        return line.getYarn().getYarnName() + " (" + qty(line.getQty()) + ")";
    }

    private static String describeSubItem(BomSubItem line) {
        return line.getSubItem().getItemName() + " (" + qty(line.getQty()) + ")";
    }

    private static String describeAccessory(BomAccessory line) {
        return line.getAccessories().getAccessoriesName() + " (" + qty(line.getQty()) + ")";
    }

    // a line with no waste set wastes nothing
    private static BigDecimal nullToZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String qty(BigDecimal value) {
        return value == null ? "-" : value.stripTrailingZeros().toPlainString();
    }
}
