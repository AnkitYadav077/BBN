package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.CustomerMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.CustomerMasterMapper;
import D.A.P.ERP.payload.request.CustomerMasterCreateRequest;
import D.A.P.ERP.payload.request.CustomerMasterUpdateRequest;
import D.A.P.ERP.payload.response.CustomerMasterResponse;
import D.A.P.ERP.repo.CustomerMasterRepository;
import D.A.P.ERP.repo.RentOrderRepository;
import D.A.P.ERP.repo.RentOrderRequestRepository;
import D.A.P.ERP.payload.request.BulkUpdateItem;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CustomerMasterService extends BaseService {

    private static final String RESOURCE = "Customer";

    private final CustomerMasterRepository customerRepository;
    private final RentOrderRepository rentOrderRepository;
    private final RentOrderRequestRepository rentOrderRequestRepository;
    private final CustomerMasterMapper customerMapper;
    private final AuditService auditService;

    @Transactional
    public CustomerMasterResponse create(CustomerMasterCreateRequest request) {
        String customerName = normalize(request.customerName());
        validateUniqueCustomerName(customerName);

        CustomerMaster customer = new CustomerMaster();
        customer.setCustomerName(customerName);
        customer.setContactPerson(normalize(request.contactPerson()));
        customer.setPhone(request.phone());
        customer.setEmail(trim(request.email()));
        customer.setBillingAddress(trim(request.billingAddress()));
        customer.setBillingCity(normalize(request.billingCity()));
        customer.setBillingState(normalize(request.billingState()));
        customer.setBillingPin(request.billingPin());
        customer.setBillingGstin(gstin(request.billingGstin()));
        customer.setDeliveryAddress(trim(request.deliveryAddress()));
        customer.setDeliveryCity(normalize(request.deliveryCity()));
        customer.setDeliveryState(normalize(request.deliveryState()));
        customer.setDeliveryPin(request.deliveryPin());
        // a customer is active unless it is explicitly created switched off
        customer.setStatus(!Boolean.FALSE.equals(request.status()));

        CustomerMaster saved = customerRepository.save(customer);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getCustomerName());
        log.info("Customer created: uid={}, customerName={}", saved.getUid(), saved.getCustomerName());

        return customerMapper.toResponse(saved);
    }

    public CustomerMasterResponse getByUid(String uid) {
        CustomerMaster customer = findByUid(uid);
        log.info("Customer fetched: uid={}", uid);

        return customerMapper.toResponse(customer);
    }

    public List<CustomerMasterResponse> getAll() {
        List<CustomerMaster> customers = customerRepository.findAll();
        log.info("All customers fetched: count={}", customers.size());

        return customerMapper.toResponseList(customers);
    }

    @Transactional
    public CustomerMasterResponse updateByUid(String uid, CustomerMasterUpdateRequest request) {
        CustomerMaster c = findByUid(uid);
        List<AuditChange> changes = new ArrayList<>();

        if (request.customerName() != null) {
            String oldName = c.getCustomerName();
            String newName = normalize(request.customerName());
            if (!newName.equals(oldName)) {
                // a rename that only changes case still belongs to this row, so it is not a duplicate
                if (!newName.equalsIgnoreCase(oldName)) {
                    validateUniqueCustomerName(newName);
                }
                changes.add(new AuditChange("customerName", oldName, newName));
                c.setCustomerName(newName);
            }
        }
        applyValue("contactPerson", normalize(request.contactPerson()), c.getContactPerson(), c::setContactPerson, changes);
        applyValue("phone", request.phone(), c.getPhone(), c::setPhone, changes);
        applyValue("email", trim(request.email()), c.getEmail(), c::setEmail, changes);
        applyValue("billingAddress", trim(request.billingAddress()), c.getBillingAddress(), c::setBillingAddress, changes);
        applyValue("billingCity", normalize(request.billingCity()), c.getBillingCity(), c::setBillingCity, changes);
        applyValue("billingState", normalize(request.billingState()), c.getBillingState(), c::setBillingState, changes);
        applyValue("billingPin", request.billingPin(), c.getBillingPin(), c::setBillingPin, changes);
        applyValue("billingGstin", gstin(request.billingGstin()), c.getBillingGstin(), c::setBillingGstin, changes);
        applyValue("deliveryAddress", trim(request.deliveryAddress()), c.getDeliveryAddress(), c::setDeliveryAddress, changes);
        applyValue("deliveryCity", normalize(request.deliveryCity()), c.getDeliveryCity(), c::setDeliveryCity, changes);
        applyValue("deliveryState", normalize(request.deliveryState()), c.getDeliveryState(), c::setDeliveryState, changes);
        applyValue("deliveryPin", request.deliveryPin(), c.getDeliveryPin(), c::setDeliveryPin, changes);
        applyValue("status", request.status(), c.isStatus(), c::setStatus, changes);
        if (changes.isEmpty()) {
            return customerMapper.toResponse(c);
        }

        auditService.recordUpdate(RESOURCE, uid, c.getCustomerName(), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        CustomerMaster updated = customerRepository.saveAndFlush(c);
        log.info("Customer updated: uid={}, customerName={}, changedFields={}", uid, updated.getCustomerName(),
                changes.stream().map(AuditChange::getFieldName).toList());

        return customerMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        CustomerMaster customer = findByUid(uid);
        if (rentOrderRepository.existsByCustomer(customer) || rentOrderRequestRepository.existsByCustomer(customer)) {
            throw new BadRequestException("Cannot delete customer " + customer.getCustomerName()
                    + " because they have rent orders or order requests; switch them off instead");
        }

        auditService.recordDelete(RESOURCE, uid, customer.getCustomerName());
        customerRepository.delete(customer);
        log.info("Customer deleted: uid={}, customerName={}", uid, customer.getCustomerName());
    }

    /**
     * The customer with this uid, or a 404.
     */
    public CustomerMaster findByUid(String uid) {
        return customerRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private void validateUniqueCustomerName(String customerName) {
        if (customerRepository.existsByCustomerNameIgnoreCase(customerName)) {
            throw new DuplicateResourceException(RESOURCE, "customerName", customerName);
        }
    }

    // addresses keep their line breaks, so they are only trimmed at the ends
    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    // "27abcde1234f1z5" -> "27ABCDE1234F1Z5"
    private static String gstin(String value) {
        return value == null ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    // bulk: the single create / update / delete, row by row, in one transaction - all rows or none

    @Transactional
    public List<CustomerMasterResponse> createAll(List<CustomerMasterCreateRequest> rows) {
        // nothing unique may repeat inside the request; checked before anything is saved
        Bulk.requireNoRepeats(rows, Bulk.field("customerName", CustomerMasterCreateRequest::customerName));
        List<CustomerMasterResponse> saved = Bulk.create(rows, this::create);
        log.info("Customer bulk created: count={}", saved.size());
        return saved;
    }

    @Transactional
    public List<CustomerMasterResponse> updateAll(List<BulkUpdateItem<CustomerMasterUpdateRequest>> rows) {
        Bulk.requireNoRepeatsInUpdates(rows, Bulk.field("customerName", CustomerMasterUpdateRequest::customerName));
        List<CustomerMasterResponse> saved = Bulk.update(rows, this::updateByUid);
        log.info("Customer bulk updated: count={}", saved.size());
        return saved;
    }

    @Transactional
    public int deleteAll(List<String> uids) {
        int deleted = Bulk.delete(uids, this::deleteByUid);
        log.info("Customer bulk deleted: count={}", deleted);
        return deleted;
    }
}
