package D.A.P.ERP.payload.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * The query parameters of GET /api/v1/stocks and /summary. Every one is optional; different
 * parameters combine with AND, and the values of one list parameter with OR. A list parameter
 * takes one value or several - repeated ({@code colorUid=A&colorUid=B}) or comma separated
 * ({@code colorUid=A,B}). Leaving a parameter out means "any".
 *
 * @param view        which tab: all (default), available, outOfStock, reserved or inUse
 * @param itemUid     only these items
 * @param itemTypeUid only items of these types
 * @param sizeUid     only items of these sizes
 * @param qualityUid  only items of these qualities
 * @param colorUid    only items of these colors
 * @param unitUid     only items in these units
 * @param itemStatus  active (default), inactive or all - the item's own status
 * @param editedOnly  true: only stock whose total has been changed by hand since it was entered
 * @param search      part of the item, type, size, quality or color name, ignoring case
 */
public record StockFilter(

        @Pattern(regexp = "(?i)all|available|outOfStock|reserved|inUse",
                message = "must be one of all, available, outOfStock, reserved, inUse")
        String view,

        @Size(max = 100) List<String> itemUid,
        @Size(max = 100) List<String> itemTypeUid,
        @Size(max = 100) List<String> sizeUid,
        @Size(max = 100) List<String> qualityUid,
        @Size(max = 100) List<String> colorUid,
        @Size(max = 100) List<String> unitUid,

        @Pattern(regexp = "(?i)active|inactive|all", message = "must be one of active, inactive, all")
        String itemStatus,

        Boolean editedOnly,

        @Size(max = 100) String search
) {
}
