package D.A.P.ERP.service;

import D.A.P.ERP.entity.UserMaster;

public abstract class BaseService {

    /**
     * Logged-in user used for auditing (createdBy / lastModifiedBy).
     * Returns null until authentication is added; wire it to the SecurityContext then.
     */
    public static UserMaster getCurrentUser() {
        return null;
    }
}
