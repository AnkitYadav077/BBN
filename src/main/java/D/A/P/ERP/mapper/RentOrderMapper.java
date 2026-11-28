package D.A.P.ERP.mapper;

import D.A.P.ERP.entity.RentOrder;
import D.A.P.ERP.entity.RentOrderItem;
import D.A.P.ERP.entity.RentOrderRequest;
import D.A.P.ERP.entity.RentOrderRequestItem;
import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.payload.response.RentOrderItemResponse;
import D.A.P.ERP.payload.response.RentOrderRequestItemResponse;
import D.A.P.ERP.payload.response.RentOrderRequestResponse;
import D.A.P.ERP.payload.response.RentOrderResponse;
import org.mapstruct.IterableMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.Named;
import org.mapstruct.ReportingPolicy;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

// entities are built in the rent order services: customers and items are looked up by uid there
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface RentOrderMapper {

    // approved orders

    // the id goes out as the order number, e.g. "SR-1", never as the bare database number
    @Mapping(target = "id", source = "orderNo")
    @Mapping(target = "customer", source = "customer.customerName")
    @Mapping(target = "customerUid", source = "customer.uid")
    @Mapping(target = "isApproved", source = "approved")
    @Mapping(target = "approvedBy", source = "approvedBy.username")
    @Mapping(target = "approvedByUid", source = "approvedBy.uid")
    RentOrderResponse toResponse(RentOrder order);

    List<RentOrderResponse> toResponseList(List<RentOrder> orders);

    @Mapping(target = "item", source = "item.itemName")
    @Mapping(target = "itemUid", source = "item.uid")
    RentOrderItemResponse toItemResponse(RentOrderItem line);

    // requests

    @Mapping(target = "id", source = "requestNo")
    @Mapping(target = "orderNo", source = "rentOrder.orderNo")
    @Mapping(target = "orderUid", source = "rentOrder.uid")
    @Mapping(target = "customer", source = "customer.customerName")
    @Mapping(target = "customerUid", source = "customer.uid")
    @Mapping(target = "requestedBy", source = "createdBy", qualifiedByName = "username")
    @Mapping(target = "requestedByUid", source = "createdBy", qualifiedByName = "userUid")
    @Mapping(target = "requestedAt", source = "createdDate")
    @Mapping(target = "decidedBy", source = "decidedBy.username")
    @Mapping(target = "decidedByUid", source = "decidedBy.uid")
    @Mapping(target = "currentOrder", ignore = true)
    @Named("requestResponse")
    RentOrderRequestResponse toRequestResponse(RentOrderRequest request);

    @IterableMapping(qualifiedByName = "requestResponse")
    List<RentOrderRequestResponse> toRequestResponseList(List<RentOrderRequest> requests);

    @Mapping(target = "lineUid", source = "rentOrderItem.uid")
    @Mapping(target = "item", source = "item.itemName")
    @Mapping(target = "itemUid", source = "item.uid")
    RentOrderRequestItemResponse toRequestItemResponse(RentOrderRequestItem line);

    /**
     * One request with the order it would change, for the approver to compare side by side.
     */
    default RentOrderRequestResponse toRequestResponse(RentOrderRequest request, RentOrderResponse currentOrder) {
        RentOrderRequestResponse r = toRequestResponse(request);
        return new RentOrderRequestResponse(r.id(), r.uid(), r.requestType(), r.status(), r.orderNo(),
                r.orderUid(), r.customer(), r.customerUid(), r.estimatedDays(), r.orderDate(), r.returnDate(),
                r.totalAmount(), r.items(), r.requestedBy(), r.requestedByUid(), r.requestedAt(), r.decidedBy(),
                r.decidedByUid(), r.decidedAt(), r.rejectionReason(), currentOrder, r.lastModifiedDate());
    }

    // createdBy is an Optional<UserMaster> on the audited base entity

    @Named("username")
    default String username(Optional<UserMaster> user) {
        return user.map(UserMaster::getUsername).orElse(null);
    }

    @Named("userUid")
    default String userUid(Optional<UserMaster> user) {
        return user.map(UserMaster::getUid).orElse(null);
    }

    default LocalDateTime unwrap(Optional<LocalDateTime> value) {
        return value.orElse(null);
    }
}
