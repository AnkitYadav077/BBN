package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.PStageMaster;
import D.A.P.ERP.entity.SubItemBom;
import D.A.P.ERP.entity.SubItemBomSubItem;
import D.A.P.ERP.entity.SubItemBomYarn;
import D.A.P.ERP.entity.SubItemMaster;
import D.A.P.ERP.entity.UnitMaster;
import D.A.P.ERP.entity.YarnMaster;
import D.A.P.ERP.entity.core.BaseEntity;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.SubItemBomMapper;
import D.A.P.ERP.payload.request.BomSubItemRequest;
import D.A.P.ERP.payload.request.BomSubItemUpdateRequest;
import D.A.P.ERP.payload.request.BomYarnRequest;
import D.A.P.ERP.payload.request.BomYarnUpdateRequest;
import D.A.P.ERP.payload.request.SubItemBomCreateRequest;
import D.A.P.ERP.payload.request.SubItemBomUpdateRequest;
import D.A.P.ERP.payload.response.BomSubItemResponse;
import D.A.P.ERP.payload.response.BomYarnResponse;
import D.A.P.ERP.payload.response.SubItemBomResponse;
import D.A.P.ERP.repo.ColourMasterRepository;
import D.A.P.ERP.repo.PStageMasterRepository;
import D.A.P.ERP.repo.SubItemBomRepository;
import D.A.P.ERP.repo.SubItemMasterRepository;
import D.A.P.ERP.repo.UnitMasterRepository;
import D.A.P.ERP.repo.YarnMasterRepository;
import D.A.P.ERP.utils.ChangeTracker;
import D.A.P.ERP.utils.SubItemBomSnapshot;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Bills of material for sub items: the yarns and smaller sub items that go into making a sub
 * item itself.
 * <p>
 * A sub item has <strong>one</strong> BOM. There is no A to D here - the types on a SKU's BOM
 * exist so an order line can pick between ways of making the same SKU, and a sub item is not
 * ordered. The unique index on the sub item holds that to one, and the check in
 * {@link #create} says so plainly rather than letting the index throw.
 * <p>
 * The two lists are independent. A BOM can be created with both, with one, or with neither and
 * filled in afterwards, and each line is added, changed and removed on its own.
 * <p>
 * Because a sub item's BOM may name another sub item, which may name another again, these BOMs
 * form a tree. A line that would put a sub item inside its own BOM - directly, or round a longer
 * loop - is refused, or the walk material requirements make would never end.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SubItemBomService extends BaseService {

    private static final String RESOURCE = "Sub item BOM";

    private final SubItemBomRepository subItemBomRepository;
    private final SubItemMasterRepository subItemMasterRepository;
    private final YarnMasterRepository yarnMasterRepository;
    private final UnitMasterRepository unitMasterRepository;
    private final PStageMasterRepository pstageMasterRepository;
    private final ColourMasterRepository colourMasterRepository;
    private final SubItemBomMapper subItemBomMapper;
    private final AuditService auditService;

    // ------------------------------------------------------------------ the BOM itself

    @Transactional
    public SubItemBomResponse create(SubItemBomCreateRequest request) {
        SubItemMaster subItem = findSubItem(request.subItemUid());
        validateNoBomYet(subItem);

        SubItemBom bom = new SubItemBom();
        bom.setSubItem(subItem);
        bom.setRemarks(request.remarks());
        // a BOM starts unapproved whatever the caller says; approving is a separate step

        buildYarns(request.yarns()).forEach(bom::addYarn);
        for (SubItemBomSubItem line : buildSubItems(request.subItems())) {
            validateNoCycle(subItem, line.getSubItem());
            bom.addSubItem(line);
        }

        SubItemBom saved = subItemBomRepository.save(bom);
        auditService.recordCreate(RESOURCE, saved.getUid(), describe(saved));
        log.info("Sub item BOM created: uid={}, subItem={}, yarns={}, subItems={}",
                saved.getUid(), subItem.getItemName(), saved.getYarns().size(),
                saved.getSubItems().size());

        return subItemBomMapper.toResponse(saved);
    }

    public SubItemBomResponse getByUid(String uid) {
        SubItemBom bom = findByUid(uid);
        log.info("Sub item BOM fetched: uid={}", uid);

        return subItemBomMapper.toResponse(bom);
    }

    public List<SubItemBomResponse> getAll() {
        List<SubItemBom> all = subItemBomRepository.findAll();
        log.info("All sub item BOMs fetched: count={}", all.size());

        return subItemBomMapper.toResponseList(all);
    }

    /**
     * The BOM of one sub item, looked up by the sub item rather than by the BOM. A sub item with
     * no BOM is a 404 - it is bought in rather than made.
     */
    public SubItemBomResponse getBySubItemUid(String subItemUid) {
        findSubItem(subItemUid);
        SubItemBom bom = subItemBomRepository.findBySubItemUid(subItemUid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "subItemUid", subItemUid));
        log.info("Sub item BOM fetched by sub item: subItemUid={}", subItemUid);

        return subItemBomMapper.toResponse(bom);
    }

    public List<SubItemBomResponse> getByStatus(boolean status) {
        List<SubItemBom> boms = subItemBomRepository.findByStatus(status);
        log.info("Sub item BOMs fetched by status: status={}, count={}", status, boms.size());

        return subItemBomMapper.toResponseList(boms);
    }

    /**
     * Marks a sub item BOM approved. Approving one that is already approved changes nothing and
     * writes no audit entry, so the button can be pressed twice without leaving a confusing trail.
     */
    @Transactional
    public SubItemBomResponse approve(String uid) {
        SubItemBom bom = findByUid(uid);
        if (bom.isStatus()) {
            return subItemBomMapper.toResponse(bom);
        }

        bom.setStatus(true);
        // what is approved is what the live lines say right now; the copy is what material
        // requirements will read until the next approval
        bom.replaceApprovedLines(SubItemBomSnapshot.of(bom));
        auditService.recordUpdate(RESOURCE, uid, describe(bom),
                List.of(new AuditChange("status", false, true)));

        SubItemBom saved = subItemBomRepository.saveAndFlush(bom);
        log.info("Sub item BOM approved: uid={}, subItem={}", uid, saved.getSubItem().getItemName());

        return subItemBomMapper.toResponse(saved);
    }

    /**
     * Changes the BOM's own fields. The sub item stays as it is, and the lists are not touched
     * here.
     */
    @Transactional
    public SubItemBomResponse updateByUid(String uid, SubItemBomUpdateRequest request) {
        SubItemBom bom = findByUid(uid);
        List<AuditChange> changes = new ArrayList<>();

        if (request.remarks() != null && !request.remarks().equals(bom.getRemarks())) {
            changes.add(new AuditChange("remarks", bom.getRemarks(), request.remarks()));
            bom.setRemarks(request.remarks());
        }
        if (request.status() != null && request.status() != bom.isStatus()) {
            changes.add(new AuditChange("status", bom.isStatus(), request.status()));
            bom.setStatus(request.status());
        }
        if (changes.isEmpty()) {
            return subItemBomMapper.toResponse(bom);
        }

        auditService.recordUpdate(RESOURCE, uid, describe(bom), changes);
        // flush so @PreUpdate sets lastModifiedDate before the response is built
        SubItemBom updated = subItemBomRepository.saveAndFlush(bom);
        log.info("Sub item BOM updated: uid={}, changedFields={}", uid,
                ChangeTracker.fieldNames(changes));

        return subItemBomMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        SubItemBom bom = findByUid(uid);
        auditService.recordDelete(RESOURCE, uid, describe(bom));
        subItemBomRepository.delete(bom);
        log.info("Sub item BOM deleted: uid={}, subItem={}", uid, bom.getSubItem().getItemName());
    }

    // ------------------------------------------------------------------ yarn lines

    public List<BomYarnResponse> getYarns(String bomUid) {
        SubItemBom bom = findByUid(bomUid);
        log.info("Sub item BOM yarn lines fetched: bomUid={}, count={}", bomUid, bom.getYarns().size());

        return subItemBomMapper.toYarnResponseList(bom.getYarns());
    }

    @Transactional
    public SubItemBomResponse addYarn(String bomUid, BomYarnRequest request) {
        SubItemBom bom = findByUid(bomUid);
        SubItemBomYarn line = buildYarn(request);
        bom.addYarn(line);

        List<AuditChange> changes = new ArrayList<>(
                List.of(new AuditChange("yarnAdded", null, describeYarn(line))));
        needsApproval(bom, changes);
        auditService.recordUpdate(RESOURCE, bomUid, describe(bom), changes);

        SubItemBom saved = subItemBomRepository.saveAndFlush(bom);
        log.info("Sub item BOM yarn line added: bomUid={}, yarn={}, qty={}", bomUid,
                line.getYarn().getYarnName(), line.getQty());

        return subItemBomMapper.toResponse(saved);
    }

    @Transactional
    public SubItemBomResponse updateYarn(String bomUid, String lineUid, BomYarnUpdateRequest request) {
        SubItemBom bom = findByUid(bomUid);
        SubItemBomYarn line = bom.getYarns().stream()
                .filter(l -> lineUid.equals(l.getUid()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Sub item BOM yarn line", "uid", lineUid));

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
            return subItemBomMapper.toResponse(bom);
        }

        List<AuditChange> entries = new ArrayList<>(label(changes, describeYarn(line)));
        needsApproval(bom, entries);
        auditService.recordUpdate(RESOURCE, bomUid, describe(bom), entries);

        SubItemBom saved = subItemBomRepository.saveAndFlush(bom);
        log.info("Sub item BOM yarn line updated: bomUid={}, lineUid={}, changedFields={}", bomUid,
                lineUid, ChangeTracker.fieldNames(changes));

        return subItemBomMapper.toResponse(saved);
    }

    @Transactional
    public void deleteYarn(String bomUid, String lineUid) {
        SubItemBom bom = findByUid(bomUid);
        SubItemBomYarn line = bom.getYarns().stream()
                .filter(l -> lineUid.equals(l.getUid()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Sub item BOM yarn line", "uid", lineUid));

        List<AuditChange> changes = new ArrayList<>(
                List.of(new AuditChange("yarnRemoved", describeYarn(line), null)));
        needsApproval(bom, changes);
        auditService.recordUpdate(RESOURCE, bomUid, describe(bom), changes);

        bom.removeYarn(line);
        subItemBomRepository.saveAndFlush(bom);
        log.info("Sub item BOM yarn line removed: bomUid={}, lineUid={}", bomUid, lineUid);
    }

    // ------------------------------------------------------------------ sub item lines

    public List<BomSubItemResponse> getSubItems(String bomUid) {
        SubItemBom bom = findByUid(bomUid);
        log.info("Sub item BOM sub item lines fetched: bomUid={}, count={}", bomUid,
                bom.getSubItems().size());

        return subItemBomMapper.toSubItemResponseList(bom.getSubItems());
    }

    @Transactional
    public SubItemBomResponse addSubItem(String bomUid, BomSubItemRequest request) {
        SubItemBom bom = findByUid(bomUid);
        SubItemBomSubItem line = buildSubItem(request);
        validateNoCycle(bom.getSubItem(), line.getSubItem());
        bom.addSubItem(line);

        List<AuditChange> changes = new ArrayList<>(
                List.of(new AuditChange("subItemAdded", null, describeSubItem(line))));
        needsApproval(bom, changes);
        auditService.recordUpdate(RESOURCE, bomUid, describe(bom), changes);

        SubItemBom saved = subItemBomRepository.saveAndFlush(bom);
        log.info("Sub item BOM sub item line added: bomUid={}, subItem={}, qty={}", bomUid,
                line.getSubItem().getItemName(), line.getQty());

        return subItemBomMapper.toResponse(saved);
    }

    @Transactional
    public SubItemBomResponse updateSubItem(String bomUid, String lineUid,
                                            BomSubItemUpdateRequest request) {
        SubItemBom bom = findByUid(bomUid);
        SubItemBomSubItem line = bom.getSubItems().stream()
                .filter(l -> lineUid.equals(l.getUid()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Sub item BOM sub item line", "uid", lineUid));

        List<AuditChange> changes = new ArrayList<>();
        if (request.subItemUid() != null) {
            SubItemMaster subItem = findSubItem(request.subItemUid());
            validateNoCycle(bom.getSubItem(), subItem);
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
            return subItemBomMapper.toResponse(bom);
        }

        List<AuditChange> entries = new ArrayList<>(label(changes, describeSubItem(line)));
        needsApproval(bom, entries);
        auditService.recordUpdate(RESOURCE, bomUid, describe(bom), entries);

        SubItemBom saved = subItemBomRepository.saveAndFlush(bom);
        log.info("Sub item BOM sub item line updated: bomUid={}, lineUid={}, changedFields={}",
                bomUid, lineUid, ChangeTracker.fieldNames(changes));

        return subItemBomMapper.toResponse(saved);
    }

    @Transactional
    public void deleteSubItem(String bomUid, String lineUid) {
        SubItemBom bom = findByUid(bomUid);
        SubItemBomSubItem line = bom.getSubItems().stream()
                .filter(l -> lineUid.equals(l.getUid()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Sub item BOM sub item line", "uid", lineUid));

        List<AuditChange> changes = new ArrayList<>(
                List.of(new AuditChange("subItemRemoved", describeSubItem(line), null)));
        needsApproval(bom, changes);
        auditService.recordUpdate(RESOURCE, bomUid, describe(bom), changes);

        bom.removeSubItem(line);
        subItemBomRepository.saveAndFlush(bom);
        log.info("Sub item BOM sub item line removed: bomUid={}, lineUid={}", bomUid, lineUid);
    }

    // ------------------------------------------------------------------ building lines

    private List<SubItemBomYarn> buildYarns(List<BomYarnRequest> requests) {
        return requests == null ? List.of() : requests.stream().map(this::buildYarn).toList();
    }

    private SubItemBomYarn buildYarn(BomYarnRequest request) {
        SubItemBomYarn line = new SubItemBomYarn();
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

    private List<SubItemBomSubItem> buildSubItems(List<BomSubItemRequest> requests) {
        return requests == null ? List.of() : requests.stream().map(this::buildSubItem).toList();
    }

    private SubItemBomSubItem buildSubItem(BomSubItemRequest request) {
        SubItemBomSubItem line = new SubItemBomSubItem();
        line.setSubItem(findSubItem(request.subItemUid()));
        line.setQty(request.qty());
        line.setWaste(request.waste());
        line.setUnit(request.unitUid() == null ? null : findUnit(request.unitUid()));
        line.setPstage(request.pstageUid() == null ? null : findPstage(request.pstageUid()));
        return line;
    }

    // ------------------------------------------------------------------ lookups and helpers

    private SubItemBom findByUid(String uid) {
        return subItemBomRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private SubItemMaster findSubItem(String uid) {
        return subItemMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Sub item", "uid", uid));
    }

    private YarnMaster findYarn(String uid) {
        return yarnMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Yarn", "uid", uid));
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
     * A sub item holds one BOM. The unique index would catch a second one anyway, as a 409 with
     * nothing to explain it, so it is said plainly here instead.
     */
    private void validateNoBomYet(SubItemMaster subItem) {
        if (subItemBomRepository.existsBySubItem(subItem)) {
            throw new DuplicateResourceException(RESOURCE, "subItem", subItem.getItemName());
        }
    }

    /**
     * Refuses a line that would put a sub item inside its own BOM.
     * <p>
     * The obvious case is a sub item listing itself. The one worth walking for is longer: A is
     * made of B, and someone then says B is made of A. Nothing would complain at the time, and
     * material requirements would go round that loop until they ran out of memory. So the
     * candidate's whole tree is walked, and the owner must not appear anywhere in it.
     */
    private void validateNoCycle(SubItemMaster owner, SubItemMaster candidate) {
        if (owner.getUid().equals(candidate.getUid())) {
            throw new BadRequestException("Sub item " + owner.getItemName()
                    + " cannot be part of its own BOM");
        }

        // breadth first from the candidate, down through whatever its own BOM asks for
        Set<String> seen = new HashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        queue.add(candidate.getUid());
        seen.add(candidate.getUid());

        while (!queue.isEmpty()) {
            for (String childUid : subItemBomRepository.childSubItemUids(queue.poll())) {
                if (owner.getUid().equals(childUid)) {
                    throw new BadRequestException("Sub item " + candidate.getItemName()
                            + " is already made from " + owner.getItemName()
                            + ", so it cannot be part of its BOM");
                }
                // a loop that does not reach the owner is still not walked twice
                if (seen.add(childUid)) {
                    queue.add(childUid);
                }
            }
        }
    }

    private static List<AuditChange> label(List<AuditChange> changes, String line) {
        return changes.stream()
                .map(c -> new AuditChange(line + "." + c.getFieldName(), c.getOldValue(), c.getNewValue()))
                .toList();
    }

    /**
     * Sends the BOM back for approval. Anything that changes what the sub item is made of has to
     * be looked at again, and until it is, material requirements go on reading the last approved
     * copy.
     * <p>
     * Remarks are left out of this on purpose: a note about a BOM does not change the BOM.
     */
    private static void needsApproval(SubItemBom bom, List<AuditChange> changes) {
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

    // the sub item's name - enough to know which BOM an audit entry belongs to
    private static String describe(SubItemBom bom) {
        return bom.getSubItem().getItemName();
    }

    private static String describeYarn(SubItemBomYarn line) {
        return line.getYarn().getYarnName() + " (" + qty(line.getQty()) + ")";
    }

    private static String describeSubItem(SubItemBomSubItem line) {
        return line.getSubItem().getItemName() + " (" + qty(line.getQty()) + ")";
    }

    // a line with no waste set wastes nothing
    private static BigDecimal nullToZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static String qty(BigDecimal value) {
        return value == null ? "-" : value.stripTrailingZeros().toPlainString();
    }
}
