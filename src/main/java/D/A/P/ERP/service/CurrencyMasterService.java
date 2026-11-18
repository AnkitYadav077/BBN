package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.CurrencyMaster;
import D.A.P.ERP.exception.BadRequestException;
import D.A.P.ERP.exception.DuplicateResourceException;
import D.A.P.ERP.exception.ResourceNotFoundException;
import D.A.P.ERP.mapper.CurrencyMasterMapper;
import D.A.P.ERP.payload.request.CurrencyMasterCreateRequest;
import D.A.P.ERP.payload.request.CurrencyMasterUpdateRequest;
import D.A.P.ERP.payload.response.CurrencyMasterResponse;
import D.A.P.ERP.repo.BuyerMasterRepository;
import D.A.P.ERP.repo.CurrencyMasterRepository;
import D.A.P.ERP.repo.SROrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CurrencyMasterService extends BaseService {

    private static final String RESOURCE = "Currency";

    private final CurrencyMasterRepository currencyMasterRepository;
    private final SROrderRepository srOrderRepository;
    private final BuyerMasterRepository buyerMasterRepository;
    private final CurrencyMasterMapper currencyMasterMapper;
    private final AuditService auditService;

    @Transactional
    public CurrencyMasterResponse create(CurrencyMasterCreateRequest request) {
        String currencyCode = normalizeCode(request.currencyCode());
        validateUniqueCurrencyCode(currencyCode);

        CurrencyMaster currency = new CurrencyMaster();
        currency.setCurrencyCode(currencyCode);
        String currencyName = normalizeName(request.currencyName());
        validateUniqueCurrencyName(currencyName);
        currency.setCurrencyName(currencyName);

        CurrencyMaster saved = currencyMasterRepository.save(currency);
        auditService.recordCreate(RESOURCE, saved.getUid(), saved.getCurrencyCode());
        log.info("Currency created: uid={}, currencyCode={}", saved.getUid(), saved.getCurrencyCode());

        return currencyMasterMapper.toResponse(saved);
    }

    public List<CurrencyMasterResponse> getAll() {
        List<CurrencyMaster> currencies = currencyMasterRepository.findAll();
        log.info("All currencies fetched: count={}", currencies.size());

        return currencyMasterMapper.toResponseList(currencies);
    }

    @Transactional
    public CurrencyMasterResponse updateByUid(String uid, CurrencyMasterUpdateRequest request) {
        CurrencyMaster currency = findByUid(uid);
        List<AuditChange> changes = new ArrayList<>();

        if (request.currencyCode() != null) {
            String oldCode = currency.getCurrencyCode();
            String newCode = normalizeCode(request.currencyCode());
            if (!newCode.equals(oldCode)) {
                validateUniqueCurrencyCode(newCode);
                changes.add(new AuditChange("currencyCode", oldCode, newCode));
                currency.setCurrencyCode(newCode);
            }
        }
        if (request.currencyName() != null) {
            String oldName = currency.getCurrencyName();
            String newName = normalizeName(request.currencyName());
            if (!Objects.equals(newName, oldName)) {
                // a rename that only changes case still belongs to this row
                if (newName != null && !newName.equalsIgnoreCase(oldName)) {
                    validateUniqueCurrencyName(newName);
                }
                changes.add(new AuditChange("currencyName", oldName, newName));
                currency.setCurrencyName(newName);
            }
        }
        if (changes.isEmpty()) {
            return currencyMasterMapper.toResponse(currency);
        }

        auditService.recordUpdate(RESOURCE, uid, currency.getCurrencyCode(), changes);

        // flush so @PreUpdate sets lastModifiedDate before the response is built
        CurrencyMaster updated = currencyMasterRepository.saveAndFlush(currency);
        log.info("Currency updated: uid={}, currencyCode={}, changedFields={}", uid, updated.getCurrencyCode(),
                changes.stream().map(AuditChange::getFieldName).toList());

        return currencyMasterMapper.toResponse(updated);
    }

    @Transactional
    public void deleteByUid(String uid) {
        CurrencyMaster currency = findByUid(uid);
        if (buyerMasterRepository.existsByCurrency(currency)) {
            throw new BadRequestException("Cannot delete currency " + currency.getCurrencyCode()
                    + " because SR orders use it");
        }
        if (buyerMasterRepository.existsByCurrency(currency)) {
            throw new BadRequestException("Cannot delete currency " + currency.getCurrencyCode()
                    + " because buyers use it");
        }

        auditService.recordDelete(RESOURCE, uid, currency.getCurrencyCode());
        currencyMasterRepository.delete(currency);
        log.info("Currency deleted: uid={}, currencyCode={}", uid, currency.getCurrencyCode());
    }

    private CurrencyMaster findByUid(String uid) {
        return currencyMasterRepository.findByUid(uid)
                .orElseThrow(() -> new ResourceNotFoundException(RESOURCE, "uid", uid));
    }

    // a currency may have no name at all, and any number of rows may leave it out
    private void validateUniqueCurrencyName(String currencyName) {
        if (currencyName != null && currencyMasterRepository.existsByCurrencyNameIgnoreCase(currencyName)) {
            throw new DuplicateResourceException(RESOURCE, "currencyName", currencyName);
        }
    }

    private void validateUniqueCurrencyCode(String currencyCode) {
        if (currencyMasterRepository.existsByCurrencyCode(currencyCode)) {
            throw new DuplicateResourceException(RESOURCE, "currencyCode", currencyCode);
        }
    }

    // " usd " -> USD
    private static String normalizeCode(String currencyCode) {
        return currencyCode.trim().toUpperCase(Locale.ROOT);
    }

    // "  US   Dollar " -> "US Dollar"; a blank name is kept as no name at all
    private static String normalizeName(String currencyName) {
        if (currencyName == null) {
            return null;
        }
        String trimmed = currencyName.trim().replaceAll("\\s+", " ");
        return trimmed.isEmpty() ? null : trimmed;
    }
}
