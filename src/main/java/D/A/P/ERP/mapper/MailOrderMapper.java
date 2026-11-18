package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.MailOrder;
import D.A.P.ERP.entity.MailOrderAttachment;
import D.A.P.ERP.entity.MailOrderFieldConfidence;
import D.A.P.ERP.entity.MailOrderItem;
import D.A.P.ERP.entity.SROrder;
import D.A.P.ERP.entity.SkuImage;
import D.A.P.ERP.payload.response.MailOrderAttachmentResponse;
import D.A.P.ERP.payload.response.MailOrderFieldConfidenceResponse;
import D.A.P.ERP.payload.response.MailOrderItemResponse;
import D.A.P.ERP.payload.response.MailOrderResponse;
import D.A.P.ERP.utils.MailAttachmentUrl;
import D.A.P.ERP.utils.SkuImageUrl;
import org.mapstruct.IterableMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.Named;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface MailOrderMapper {

    /**
     * One mail in full, for the screen that shows it on its own: the mail's own text and the raw
     * reading included.
     */
    @Mapping(target = "buyer", source = "buyer.buyerName")
    @Mapping(target = "buyerUid", source = "buyer.uid")
    @Mapping(target = "buyerMatched", expression = "java(mailOrder.getBuyer() != null)")
    @Mapping(target = "currency", source = "currency.currencyCode")
    @Mapping(target = "currencyUid", source = "currency.uid")
    @Mapping(target = "merchandiser", source = "merchandiser.username")
    @Mapping(target = "merchandiserUid", source = "merchandiser.uid")
    @Mapping(target = "marketingHead", source = "marketingHead.username")
    @Mapping(target = "marketingHeadUid", source = "marketingHead.uid")
    @Mapping(target = "productHead", source = "productHead.username")
    @Mapping(target = "productHeadUid", source = "productHead.uid")
    @Mapping(target = "srNo", source = "srOrder.ion", qualifiedByName = "prefixedIon")
    @Mapping(target = "srUid", source = "srOrder.uid")
    MailOrderResponse toResponse(MailOrder mailOrder);

    /**
     * The same mail for a list.
     * <p>
     * The mail body and the raw reading are left out, and that is not tidiness: a page of fifty
     * mails would otherwise carry fifty whole PDFs' worth of text, which nothing on the list
     * screen shows.
     */
    @Mapping(target = "bodyText", ignore = true)
    @Mapping(target = "extractedJson", ignore = true)
    @Mapping(target = "buyer", source = "buyer.buyerName")
    @Mapping(target = "buyerUid", source = "buyer.uid")
    // on the list too, so "3 mails waiting for a buyer" needs no second call
    @Mapping(target = "buyerMatched", expression = "java(mailOrder.getBuyer() != null)")
    @Mapping(target = "currency", source = "currency.currencyCode")
    @Mapping(target = "currencyUid", source = "currency.uid")
    @Mapping(target = "merchandiser", source = "merchandiser.username")
    @Mapping(target = "merchandiserUid", source = "merchandiser.uid")
    @Mapping(target = "marketingHead", source = "marketingHead.username")
    @Mapping(target = "marketingHeadUid", source = "marketingHead.uid")
    @Mapping(target = "productHead", source = "productHead.username")
    @Mapping(target = "productHeadUid", source = "productHead.uid")
    @Mapping(target = "srNo", source = "srOrder.ion", qualifiedByName = "prefixedIon")
    @Mapping(target = "srUid", source = "srOrder.uid")
    @Named("summary")
    MailOrderResponse toSummaryResponse(MailOrder mailOrder);

    @IterableMapping(qualifiedByName = "summary")
    List<MailOrderResponse> toResponseList(List<MailOrder> mailOrders);

    @Mapping(target = "field", source = "fieldName")
    @Mapping(target = "line", source = "lineOrder")
    @Mapping(target = "value", source = "valueText")
    MailOrderFieldConfidenceResponse toFieldConfidenceResponse(MailOrderFieldConfidence field);

    List<MailOrderFieldConfidenceResponse> toFieldConfidenceResponseList(
            List<MailOrderFieldConfidence> fields);

    @Mapping(target = "itemCode", source = "itemCodeText")
    @Mapping(target = "itemName", source = "itemNameText")
    @Mapping(target = "size", source = "sizeText")
    @Mapping(target = "colour", source = "colourText")
    @Mapping(target = "unit", source = "unitText")
    @Mapping(target = "prodHead", source = "prodHead.username")
    @Mapping(target = "prodHeadUid", source = "prodHead.uid")
    @Mapping(target = "sku", source = "sku.itemCode")
    @Mapping(target = "skuUid", source = "sku.uid")
    @Mapping(target = "styleName", source = "sku.styleName")
    @Mapping(target = "imageUrl", source = "sku.image", qualifiedByName = "skuImageUrl")
    MailOrderItemResponse toItemResponse(MailOrderItem item);

    List<MailOrderItemResponse> toItemResponseList(List<MailOrderItem> items);

    @Mapping(target = "downloadUrl", expression = "java(D.A.P.ERP.utils.MailAttachmentUrl.of("
            + "attachment.getMailOrder() == null ? null : attachment.getMailOrder().getUid(), "
            + "attachment.getStoragePath() == null ? null : attachment.getUid()))")
    @Mapping(target = "hasText", expression = "java(org.springframework.util.StringUtils.hasText("
            + "attachment.getExtractedText()))")
    MailOrderAttachmentResponse toAttachmentResponse(MailOrderAttachment attachment);

    List<MailOrderAttachmentResponse> toAttachmentResponseList(List<MailOrderAttachment> attachments);

    /** SR-12, the way the rest of the ERP writes an order number. */
    @Named("prefixedIon")
    default String prefixedIon(Long ion) {
        return ion == null ? null : SROrder.ION_PREFIX + ion;
    }

    @Named("skuImageUrl")
    default String skuImageUrl(SkuImage image) {
        return image == null || image.getSku() == null ? null : SkuImageUrl.of(image.getSku().getUid());
    }

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
