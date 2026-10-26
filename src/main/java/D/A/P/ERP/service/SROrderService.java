package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.BuyerMaster;
import D.A.P.ERP.entity.CurrencyMaster;
import D.A.P.ERP.entity.SROrder;
import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.SROrderMapper;
import D.A.P.ERP.payload.request.SROrderCreateRequest;
import D.A.P.ERP.payload.request.SROrderUpdateRequest;
import D.A.P.ERP.payload.response.SROrderResponse;
import D.A.P.ERP.repo.BuyerMasterRepository;
import D.A.P.ERP.repo.CurrencyMasterRepository;
import D.A.P.ERP.repo.SROrderRepository;
import D.A.P.ERP.repo.UserMasterRepository;
import D.A.P.ERP.utils.ChangeTracker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.function.Consumer;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SROrderService extends BaseService {

    private static final String RESOURCE = "SR order";

    private final SROrderRepository srOrderRepository;
    private final BuyerMasterRepository buyerMasterRepository;
    private final CurrencyMasterRepository currencyMasterRepository;
    private final UserMasterRepository userMasterRepository;
    private final SROrderMapper srOrderMapper;
    private final AuditService auditService;

    @Transactional
    public SROrderResponse create(SROrderCreateRequest request) {
        SROrder order = srOrderMapper.toEntity(request);
        // the next number in the series; the unique column stops two orders ever sharing one
        order.setIon(srOrderRepository.highestIon() + 1);
        order.setBuyer(findBuyerByUid(request.buyerUid()));
        order.setCurrency(findCurrencyByUidOrNull(request.currencyUid()));
        order.setMerchandiser(findUserByUidOrNull(request.merchandiserUid()));
        order.setMarketingHead(findUserByUidOrNull(request.marketingHeadUid()));
        order.setProductHead(findUserByUidOrNull(request.productHeadUid()));

        SROrder saved = srOrderRepository.save(order);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getBuyerOrderNo());
        log.info("SR order created: uid={}, ion={}{}, buyerOrderNo={}", saved.getUid(), SROrder.ION_PREFIX,
                saved.getIon(), saved.getBuyerOrderNo());

        return srOrderMapper.toResponse(saved);
    }

    public SROrderResponse getByUid(String uid) {
        SROrder order = findByUid(uid);
        log.info("SR order fetched: uid={}", uid);

        return srOrderMapper.toResponse(order);
    }

    public List<SROrderResponse> getAll() {
        List<SROrder> orders = srOrderRepository.findAll();
        log.info("All SR orders fetched: count={}", orders.size());

        return srOrderMapper.toResponseList(orders);
    }

    @Transactional
    public SROrderResponse updateByUid(String uid, SROrderUpdateRequest request) {
        SROrder order = findByUid(uid);
        List<AuditChange> changes = ChangeTracker.changes(request, order);

        // the four links are chosen by uid, so they are compared and swapped by hand
        if (request.buyerUid() != null && !request.buyerUid().equals(order.getBuyer().getUid())) {
            BuyerMaster newBuyer = findBuyerByUid(request.buyerUid());
            changes.add(new AuditChange("buyer", order.getBuyer().getBuyerName(), newBuyer.getBuyerName()));
            order.setBuyer(newBuyer);
        }
        if (request.currencyUid() != null
                && !request.currencyUid().equals(order.getCurrency() != null ? order.getCurrency().getUid() : null)) {
            CurrencyMaster newCurrency = findCurrencyByUid(request.currencyUid());
            String oldCode = order.getCurrency() != null ? order.getCurrency().getCurrencyCode() : null;
            changes.add(new AuditChange("currency", oldCode, newCurrency.getCurrencyCode()));
            order.setCurrency(newCurrency);
        }
        applyUserChange("merchandiser", request.merchandiserUid(), order.getMerchandiser(),
                order::setMerchandiser, changes);
        applyUserChange("marketingHead", request.marketingHeadUid(), order.getMarketingHead(),
                order::setMarketingHead, changes);
        applyUserChange("productHead", request.productHeadUid(), order.getProductHead(),
                order::setProductHead, changes);

        srOrderMapper.updateEntity(request, order);
        auditService.recordUpdate(RESOURCE, uid, order.getBuyerOrderNo(), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        SROrder updated = srOrderRepository.saveAndFlush(order);
        log.info("SR order updated: uid={}, buyerOrderNo={}, changedFields={}", uid, updated.getBuyerOrderNo(),
                ChangeTracker.fieldNames(changes));

        return srOrderMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        SROrder order = findByUid(uid);

        auditService.recordDelete(RESOURCE, uid, order.getBuyerOrderNo());
        srOrderRepository.delete(order);
        log.info("SR order deleted: uid={}, buyerOrderNo={}", uid, order.getBuyerOrderNo());
    }

    private void applyUserChange(String fieldName, String newUid, UserMaster current,
                                 Consumer<UserMaster> setter, List<AuditChange> changes) {
        String currentUid = current != null ? current.getUid() : null;
        if (newUid == null || newUid.equals(currentUid)) {
            return;
        }
        UserMaster newUser = findUserByUid(newUid);
        changes.add(new AuditChange(fieldName, current != null ? current.getUsername() : null, newUser.getUsername()));
        setter.accept(newUser);
    }

    private SROrder findByUid(String uid) {
        return srOrderRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private BuyerMaster findBuyerByUid(String buyerUid) {
        return buyerMasterRepository.findByUid(buyerUid)
                .orElseThrow(() -> new ResourceNotFoundException("Buyer", "uid", buyerUid));
    }

    // the currency is optional on an order, so no uid means no currency
    private CurrencyMaster findCurrencyByUidOrNull(String currencyUid) {
        return currencyUid == null ? null : findCurrencyByUid(currencyUid);
    }

    private CurrencyMaster findCurrencyByUid(String currencyUid) {
        return currencyMasterRepository.findByUid(currencyUid)
                .orElseThrow(() -> new ResourceNotFoundException("Currency", "uid", currencyUid));
    }

    // the three user fields are optional, so no uid means nobody is set
    private UserMaster findUserByUidOrNull(String userUid) {
        return userUid == null ? null : findUserByUid(userUid);
    }

    private UserMaster findUserByUid(String userUid) {
        return userMasterRepository.findByUid(userUid)
                .orElseThrow(() -> new ResourceNotFoundException("User", "uid", userUid));
    }
}
