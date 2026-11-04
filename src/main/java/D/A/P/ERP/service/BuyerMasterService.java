package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.BuyerMaster;
import D.A.P.ERP.entity.CurrencyMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.BuyerMasterMapper;
import D.A.P.ERP.payload.request.BuyerMasterCreateRequest;
import D.A.P.ERP.payload.request.BuyerMasterUpdateRequest;
import D.A.P.ERP.payload.response.BuyerMasterResponse;
import D.A.P.ERP.repo.BuyerMasterRepository;
import D.A.P.ERP.repo.CurrencyMasterRepository;
import D.A.P.ERP.repo.SKUMasterRepository;
import D.A.P.ERP.utils.ChangeTracker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BuyerMasterService extends BaseService {

    private static final String RESOURCE = "Buyer";

    private final BuyerMasterRepository buyerMasterRepository;
    private final CurrencyMasterRepository currencyMasterRepository;
    private final SKUMasterRepository skuMasterRepository;
    private final BuyerMasterMapper buyerMasterMapper;
    private final AuditService auditService;

    @Transactional
    public BuyerMasterResponse create(BuyerMasterCreateRequest request) {
        validateUniqueBuyerCode(request.buyerCode());
        validateUniqueBuyerName(request.buyerName());

        BuyerMaster buyer = buyerMasterMapper.toEntity(request);
        buyer.setCurrency(findCurrencyByUid(request.currencyUid()));

        BuyerMaster saved = buyerMasterRepository.save(buyer);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getBuyerName());
        log.info("Buyer created: uid={}, buyerCode={}", saved.getUid(), saved.getBuyerCode());

        return buyerMasterMapper.toResponse(saved);
    }

    public BuyerMasterResponse getByUid(String uid) {
        BuyerMaster buyer = findByUid(uid);
        log.info("Buyer fetched: uid={}", uid);

        return buyerMasterMapper.toResponse(buyer);
    }

    public List<BuyerMasterResponse> getAll() {
        List<BuyerMaster> buyers = buyerMasterRepository.findAll();
        log.info("All buyers fetched: count={}", buyers.size());

        return buyerMasterMapper.toResponseList(buyers);
    }

    @Transactional
    public BuyerMasterResponse updateByUid(String uid, BuyerMasterUpdateRequest request) {
        BuyerMaster buyer = findByUid(uid);
        List<AuditChange> changes = ChangeTracker.changes(request, buyer);

        if (request.buyerCode() != null && !request.buyerCode().equals(buyer.getBuyerCode())) {
            validateUniqueBuyerCode(request.buyerCode());
        }
        // a rename that only changes case still belongs to this row, so it is no duplicate
        if (request.buyerName() != null && !request.buyerName().equalsIgnoreCase(buyer.getBuyerName())) {
            validateUniqueBuyerName(request.buyerName());
        }

        if (request.currencyUid() != null && !request.currencyUid().equals(buyer.getCurrency().getUid())) {
            CurrencyMaster newCurrency = findCurrencyByUid(request.currencyUid());
            changes.add(new AuditChange("currency", buyer.getCurrency().getCurrencyCode(),
                    newCurrency.getCurrencyCode()));
            buyer.setCurrency(newCurrency);
        }

        buyerMasterMapper.updateEntity(request, buyer);
        auditService.recordUpdate(RESOURCE, uid, buyer.getBuyerName(), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        BuyerMaster updated = buyerMasterRepository.saveAndFlush(buyer);
        log.info("Buyer updated: uid={}, buyerCode={}, changedFields={}", uid, updated.getBuyerCode(),
                ChangeTracker.fieldNames(changes));

        return buyerMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        BuyerMaster buyer = findByUid(uid);
        if (skuMasterRepository.existsByBuyer(buyer)) {
            throw new BadRequestException("Cannot delete buyer " + buyer.getBuyerName() + " because SKUs use it");
        }

        auditService.recordDelete(RESOURCE, uid, buyer.getBuyerName());
        buyerMasterRepository.delete(buyer);
        log.info("Buyer deleted: uid={}, buyerCode={}", uid, buyer.getBuyerCode());
    }

    private BuyerMaster findByUid(String uid) {
        return buyerMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    private CurrencyMaster findCurrencyByUid(String currencyUid) {
        return currencyMasterRepository.findByUid(currencyUid)
                .orElseThrow(() -> new ResourceNotFoundException("Currency", "uid", currencyUid));
    }

    private void validateUniqueBuyerName(String buyerName) {
        if (buyerMasterRepository.existsByBuyerNameIgnoreCase(buyerName)) {
            throw new DuplicateResourceException(RESOURCE, "buyerName", buyerName);
        }
    }

    /**
     * Refuses a code another buyer already has. A buyer with no code yet clashes with nobody -
     * two buyers waiting to be coded are two buyers, not the same one twice.
     */
    private void validateUniqueBuyerCode(String buyerCode) {
        if (buyerCode == null) {
            return;
        }
        if (buyerMasterRepository.existsByBuyerCode(buyerCode)) {
            throw new DuplicateResourceException(RESOURCE, "buyerCode", buyerCode);
        }
    }
}
