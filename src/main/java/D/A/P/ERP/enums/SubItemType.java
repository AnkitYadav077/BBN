package D.A.P.ERP.enums;

/**
 * How a sub item comes to exist: bought ready made, or made to order by someone else out of
 * material we send them.
 * <p>
 * The difference decides what is actually purchased for it. A {@code PURCHASE} sub item is
 * bought as it is, so a purchase order is cut for the sub item itself. A {@code JOB_WORK} one is
 * made elsewhere from material we supply, so what has to be bought is what its own BOM is made
 * of - the yarn and the smaller sub items - and not the sub item.
 */
public enum SubItemType {
    JOB_WORK,
    PURCHASE
}
