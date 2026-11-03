package D.A.P.ERP.payload.response;

import java.time.LocalDateTime;

/**
 * One vendor. Every field but the identifiers can be null, because every field is optional when
 * the vendor is entered.
 */
public record VendorMasterResponse(
        Long id,
        String uid,
        String supplierName,
        String code,
        String vendorType,
        String vendorTypeUid,
        String supplierLocality,
        String gstNumber,
        String panNumber,
        boolean status,
        String addressLine1,
        String addressLine2,
        String city,
        String pinCode,
        String state,
        String contactPerson,
        String mobile,
        String email,
        String ifsc,
        String accountNo,
        String bankName,
        String branch,
        Integer paymentTermsDays,
        LocalDateTime createdDate,
        LocalDateTime lastModifiedDate
) {
}
