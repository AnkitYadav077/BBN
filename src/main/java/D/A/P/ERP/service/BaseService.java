package D.A.P.ERP.service;

import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.entity.core.CurrentUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public abstract class BaseService {

    /**
     * Logged-in user from the SecurityContext, used for auditing (createdBy / lastModifiedBy).
     * Returns null when there is no logged-in user, e.g. for public APIs or startup tasks.
     */
    public static UserMaster getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof CurrentUser currentUser) {
            return currentUser.getUser();
        }
        return null;
    }
}
