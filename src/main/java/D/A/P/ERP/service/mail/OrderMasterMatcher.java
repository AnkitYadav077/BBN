package D.A.P.ERP.service.mail;

import D.A.P.ERP.entity.BuyerMaster;
import D.A.P.ERP.entity.ColourMaster;
import D.A.P.ERP.entity.SKUMaster;
import D.A.P.ERP.entity.SizeMaster;
import D.A.P.ERP.payload.ai.ExtractedOrderItem;
import D.A.P.ERP.repo.BuyerMasterRepository;
import D.A.P.ERP.repo.ColourMasterRepository;
import D.A.P.ERP.repo.SKUMasterRepository;
import D.A.P.ERP.repo.SizeMasterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;

/**
 * Turns the words an order used into the master records they mean.
 * <p>
 * This is where the extraction stops and the ERP begins. The model produced text - "ABC
 * Textile", "ABC-101", "USD" - and this class is the only thing that decides which row of which
 * master that text is. It is ordinary Java doing ordinary lookups, and that is deliberate: a
 * model that produced uids directly would produce ones that look exactly right and do not
 * exist.
 * <p>
 * Every match here is exact, bar case. Nothing is matched on resemblance. A wrong match is the
 * worst failure this pipeline has, because it is invisible: the order looks complete, the admin
 * sees a filled-in row, and the mistake only surfaces when the wrong rug is on a lorry. No match
 * is loud by comparison - the mail stops and waits for a person.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderMasterMatcher {

    private final BuyerMasterRepository buyerMasterRepository;
    private final SKUMasterRepository skuMasterRepository;
    private final ColourMasterRepository colourMasterRepository;
    private final SizeMasterRepository sizeMasterRepository;

    /**
     * The buyer this order is for, if the name is one we hold.
     */
    public Optional<BuyerMaster> buyer(String buyerName) {
        if (!StringUtils.hasText(buyerName)) {
            return Optional.empty();
        }
        Optional<BuyerMaster> found = buyerMasterRepository.findByBuyerNameIgnoreCase(buyerName.trim());
        if (found.isEmpty()) {
            log.info("No buyer matches \"{}\"; the mail will wait for an admin to choose one",
                    buyerName.trim());
        }
        return found;
    }

    /**
     * The colour a line names, if it is one we hold.
     * <p>
     * This is what lets a SKU created from a mail carry a colour the way a hand-made one does -
     * as a link to {@code colour_master}, not as the buyer's word. A colour we do not hold comes
     * back empty and the SKU is made without one, which is honest: inventing a colour row from a
     * word in a PDF would put a master record into the system that nobody chose.
     */
    public Optional<ColourMaster> colour(String colourText) {
        if (!StringUtils.hasText(colourText)) {
            return Optional.empty();
        }
        return colourMasterRepository.findByColourNameIgnoreCase(colourText.trim());
    }

    /**
     * The size a line names, if it is one we hold. Same rule as the colour above.
     */
    public Optional<SizeMaster> size(String sizeText) {
        if (!StringUtils.hasText(sizeText)) {
            return Optional.empty();
        }
        return sizeMasterRepository.findBySizeNameIgnoreCase(sizeText.trim());
    }

    /**
     * The SKU a line means, tried four ways in order of how firmly each identifies one thing.
     * <p>
     * The code the buyer wrote is the strongest: it is a code, meant to pick out one item. The
     * barcode is as strong but rarer in an order. The name the buyer knows it by and our own
     * style name are weaker, because two SKUs can share them - a style made in three sizes - so
     * they only count when exactly one SKU has that name. More than one and this returns
     * nothing, which sends the line to an admin rather than letting a coin toss decide which
     * size gets made.
     */
    public Optional<SKUMaster> sku(ExtractedOrderItem item) {
        if (StringUtils.hasText(item.itemCode())) {
            String code = item.itemCode().trim();
            Optional<SKUMaster> byCode = skuMasterRepository.findByItemCodeIgnoreCase(code)
                    .or(() -> skuMasterRepository.findByBarcodeNoIgnoreCase(code));
            if (byCode.isPresent()) {
                return byCode;
            }
        }
        if (StringUtils.hasText(item.itemName())) {
            String name = item.itemName().trim();
            return onlyOne(skuMasterRepository.findByBuyerSkuNameIgnoreCase(name), name)
                    .or(() -> onlyOne(skuMasterRepository.findByStyleNameIgnoreCase(name), name));
        }
        return Optional.empty();
    }

    /**
     * A date the extraction already wrote as yyyy-MM-dd, turned into a real one.
     * <p>
     * No other format is tried. The extraction is told to normalise dates and to return null
     * where it cannot - working a second guess at the format out here would undo exactly the
     * caution that rule exists for.
     */
    public LocalDate date(String text) {
        if (!StringUtils.hasText(text)) {
            return null;
        }
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException e) {
            log.warn("Ignoring a date that is not yyyy-MM-dd: {}", text);
            return null;
        }
    }

    private static Optional<SKUMaster> onlyOne(List<SKUMaster> matches, String name) {
        if (matches.size() == 1) {
            return Optional.of(matches.getFirst());
        }
        if (matches.size() > 1) {
            log.info("\"{}\" matches {} SKUs, so none was chosen", name, matches.size());
        }
        return Optional.empty();
    }
}
