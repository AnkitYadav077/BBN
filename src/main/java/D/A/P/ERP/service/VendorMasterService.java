package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.VendorMaster;
import D.A.P.ERP.entity.VendorTypeMaster;
import D.A.P.ERP.enums.SupplierLocality;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.VendorMasterMapper;
import D.A.P.ERP.payload.request.VendorMasterRequest;
import D.A.P.ERP.payload.response.VendorMasterResponse;
import D.A.P.ERP.repo.ProductionOrderRepository;
import D.A.P.ERP.repo.PurchaseOrderRepository;
import D.A.P.ERP.repo.VendorMasterRepository;
import D.A.P.ERP.repo.VendorTypeMasterRepository;
import D.A.P.ERP.utils.ChangeTracker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Who material is bought from.
 * <p>
 * Every field is optional, so a vendor can be started as a name and filled in as the paperwork
 * arrives. What is not optional is that the four fields which identify a supplier - the code, the
 * name, the GST number and the PAN - are not repeated on a second row. An empty one never
 * clashes: two vendors with no GST number yet are two different vendors.
 * <p>
 * A PATCH changes only the fields it sends. Leaving one out means "do not touch it".
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VendorMasterService extends BaseService {

    private static final String RESOURCE = "Vendor";

    private final VendorMasterRepository vendorMasterRepository;
    private final VendorTypeMasterRepository vendorTypeMasterRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final ProductionOrderRepository productionOrderRepository;
    private final VendorMasterMapper vendorMasterMapper;
    private final AuditService auditService;

    @Transactional
    public VendorMasterResponse create(VendorMasterRequest request) {
        VendorMaster entity = new VendorMaster();

        String supplierName = normalize(request.supplierName());
        String code = normalize(request.code());
        String gstNumber = upper(request.gstNumber());
        String panNumber = upper(request.panNumber());
        validateNoDuplicate(supplierName, code, gstNumber, panNumber, null);

        entity.setSupplierName(supplierName);
        entity.setCode(code);
        entity.setGstNumber(gstNumber);
        entity.setPanNumber(panNumber);
        entity.setVendorType(request.vendorTypeUid() == null ? null : findType(request.vendorTypeUid()));
        entity.setSupplierLocality(parseLocality(request.supplierLocality()));
        // a vendor is active unless the caller says otherwise
        entity.setStatus(request.status() == null || request.status());
        entity.setAddressLine1(normalize(request.addressLine1()));
        entity.setAddressLine2(normalize(request.addressLine2()));
        entity.setCity(normalize(request.city()));
        entity.setPinCode(normalize(request.pinCode()));
        entity.setState(normalize(request.state()));
        entity.setContactPerson(normalize(request.contactPerson()));
        entity.setMobile(normalize(request.mobile()));
        entity.setEmail(lower(request.email()));
        entity.setIfsc(upper(request.ifsc()));
        entity.setAccountNo(normalize(request.accountNo()));
        entity.setBankName(normalize(request.bankName()));
        entity.setBranch(normalize(request.branch()));
        entity.setPaymentTermsDays(request.paymentTermsDays());

        VendorMaster saved = vendorMasterRepository.save(entity);
        auditService.recordCreate(RESOURCE, saved.getUid(), describe(saved));
        log.info("Vendor created: uid={}, code={}", saved.getUid(), saved.getCode());

        return vendorMasterMapper.toResponse(saved);
    }

    public VendorMasterResponse getByUid(String uid) {
        VendorMaster entity = findByUid(uid);
        log.info("Vendor fetched: uid={}", uid);

        return vendorMasterMapper.toResponse(entity);
    }

    public List<VendorMasterResponse> getAll() {
        List<VendorMaster> all = vendorMasterRepository.findAll();
        log.info("All vendors fetched: count={}", all.size());

        return vendorMasterMapper.toResponseList(all);
    }

    /**
     * The vendors still in use, or the ones switched off. The lists people pick from want the
     * first.
     */
    public List<VendorMasterResponse> getByStatus(boolean status) {
        List<VendorMaster> vendors = vendorMasterRepository.findByStatus(status);
        log.info("Vendors fetched by status: status={}, count={}", status, vendors.size());

        return vendorMasterMapper.toResponseList(vendors);
    }

    @Transactional
    public VendorMasterResponse updateByUid(String uid, VendorMasterRequest request) {
        VendorMaster entity = findByUid(uid);

        String supplierName = normalize(request.supplierName());
        String code = normalize(request.code());
        String gstNumber = upper(request.gstNumber());
        String panNumber = upper(request.panNumber());
        validateNoDuplicate(supplierName, code, gstNumber, panNumber, uid);

        List<AuditChange> changes = ChangeTracker.changes(request, entity);
        // the type is a uid in the request and an entity on the row, so ChangeTracker can only
        // ever see them as different; it is compared properly below
        changes.removeIf(change -> "vendorTypeUid".equals(change.getFieldName()));

        apply(supplierName, entity::getSupplierName, entity::setSupplierName);
        apply(code, entity::getCode, entity::setCode);
        apply(gstNumber, entity::getGstNumber, entity::setGstNumber);
        apply(panNumber, entity::getPanNumber, entity::setPanNumber);
        apply(normalize(request.addressLine1()), entity::getAddressLine1, entity::setAddressLine1);
        apply(normalize(request.addressLine2()), entity::getAddressLine2, entity::setAddressLine2);
        apply(normalize(request.city()), entity::getCity, entity::setCity);
        apply(normalize(request.pinCode()), entity::getPinCode, entity::setPinCode);
        apply(normalize(request.state()), entity::getState, entity::setState);
        apply(normalize(request.contactPerson()), entity::getContactPerson, entity::setContactPerson);
        apply(normalize(request.mobile()), entity::getMobile, entity::setMobile);
        apply(lower(request.email()), entity::getEmail, entity::setEmail);
        apply(upper(request.ifsc()), entity::getIfsc, entity::setIfsc);
        apply(normalize(request.accountNo()), entity::getAccountNo, entity::setAccountNo);
        apply(normalize(request.bankName()), entity::getBankName, entity::setBankName);
        apply(normalize(request.branch()), entity::getBranch, entity::setBranch);

        if (request.paymentTermsDays() != null) {
            entity.setPaymentTermsDays(request.paymentTermsDays());
        }
        if (request.status() != null && request.status() != entity.isStatus()) {
            changes.add(new AuditChange("status", entity.isStatus(), request.status()));
            entity.setStatus(request.status());
        }
        if (request.supplierLocality() != null) {
            SupplierLocality locality = parseLocality(request.supplierLocality());
            if (locality != entity.getSupplierLocality()) {
                changes.add(new AuditChange("supplierLocality", entity.getSupplierLocality(), locality));
                entity.setSupplierLocality(locality);
            }
        }
        if (request.vendorTypeUid() != null) {
            VendorTypeMaster type = findType(request.vendorTypeUid());
            String currentUid = entity.getVendorType() == null ? null : entity.getVendorType().getUid();
            if (!Objects.equals(currentUid, type.getUid())) {
                changes.add(new AuditChange("vendorType",
                        entity.getVendorType() == null ? null : entity.getVendorType().getVendorTypeName(),
                        type.getVendorTypeName()));
                entity.setVendorType(type);
            }
        }

        if (changes.isEmpty()) {
            return vendorMasterMapper.toResponse(entity);
        }

        auditService.recordUpdate(RESOURCE, uid, describe(entity), changes);
        // flush so @PreUpdate sets lastModifiedDate before the response is built
        VendorMaster updated = vendorMasterRepository.saveAndFlush(entity);
        log.info("Vendor updated: uid={}, changedFields={}", uid, ChangeTracker.fieldNames(changes));

        return vendorMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        VendorMaster entity = findByUid(uid);

        if (purchaseOrderRepository.existsByVendor(entity)) {
            throw new BadRequestException("Cannot delete vendor " + describe(entity)
                    + " because purchase orders are on it. Set status false to retire it instead.");
        }
        if (productionOrderRepository.existsByVendor(entity)) {
            throw new BadRequestException("Cannot delete vendor " + describe(entity)
                    + " because production orders are on it. Set status false to retire it"
                    + " instead.");
        }

        auditService.recordDelete(RESOURCE, uid, describe(entity));
        vendorMasterRepository.delete(entity);
        log.info("Vendor deleted: uid={}, code={}", uid, entity.getCode());
    }

    // ------------------------------------------------------------------ helpers

    private VendorMaster findByUid(String uid) {
        return vendorMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private VendorTypeMaster findType(String uid) {
        return vendorTypeMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException("Vendor type", "uid", uid));
    }

    /**
     * Sets a field when the request gave one, and leaves it alone when it did not. Leaving a
     * field out of a PATCH means "do not touch it" rather than "clear it".
     */
    private static void apply(String value, Supplier<String> current, Consumer<String> setter) {
        if (value != null && !value.equals(current.get())) {
            setter.accept(value);
        }
    }

    /**
     * Refuses a vendor that repeats another's code, name, GST number or PAN.
     * <p>
     * Any one of the four identifies a supplier, so each is checked on its own and the refusal
     * names the one that clashed. A value not given is not checked - the same supplier entered
     * twice will clash on something, but two vendors with no GST number yet are not the same
     * vendor.
     *
     * @param excludeUid the row being edited, so it does not clash with itself; null on create
     */
    private void validateNoDuplicate(String supplierName, String code, String gstNumber,
                                     String panNumber, String excludeUid) {
        check("supplierName", supplierName, excludeUid,
                vendorMasterRepository::existsBySupplierNameIgnoreCase,
                vendorMasterRepository::existsBySupplierNameIgnoreCaseAndUidNot);
        check("code", code, excludeUid,
                vendorMasterRepository::existsByCodeIgnoreCase,
                vendorMasterRepository::existsByCodeIgnoreCaseAndUidNot);
        check("gstNumber", gstNumber, excludeUid,
                vendorMasterRepository::existsByGstNumberIgnoreCase,
                vendorMasterRepository::existsByGstNumberIgnoreCaseAndUidNot);
        check("panNumber", panNumber, excludeUid,
                vendorMasterRepository::existsByPanNumberIgnoreCase,
                vendorMasterRepository::existsByPanNumberIgnoreCaseAndUidNot);
    }

    private static void check(String field, String value, String excludeUid,
                              Predicate<String> taken, BiPredicate<String, String> takenByAnother) {
        if (value == null) {
            return;
        }
        boolean clash = excludeUid == null
                ? taken.test(value)
                : takenByAnother.test(value, excludeUid);
        if (clash) {
            throw new DuplicateResourceException(RESOURCE, field, value);
        }
    }

    private static SupplierLocality parseLocality(String locality) {
        if (locality == null) {
            return null;
        }
        try {
            return SupplierLocality.valueOf(locality.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("supplierLocality must be IN_HOUSE or OUTSIDE");
        }
    }

    // the code and the name are what an audit entry is read by; either may be missing
    private static String describe(VendorMaster vendor) {
        List<String> parts = new ArrayList<>(2);
        if (vendor.getCode() != null) {
            parts.add(vendor.getCode());
        }
        if (vendor.getSupplierName() != null) {
            parts.add(vendor.getSupplierName());
        }
        return parts.isEmpty() ? vendor.getUid() : String.join(" - ", parts);
    }

    // "  Acme   Yarns " -> "Acme Yarns"; an empty string counts as nothing given
    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim().replaceAll("\\s+", " ");
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String upper(String value) {
        String normalized = normalize(value);
        return normalized == null ? null : normalized.toUpperCase(Locale.ROOT);
    }

    private static String lower(String value) {
        String normalized = normalize(value);
        return normalized == null ? null : normalized.toLowerCase(Locale.ROOT);
    }
}
