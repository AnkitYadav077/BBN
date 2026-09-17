package D.A.P.ERP.entity.core;

import D.A.P.ERP.entity.UserMaster;
import lombok.Getter;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;

/**
 * Logged-in user stored in the SecurityContext. Username is the login id and
 * the user's role becomes the authority, e.g. ROLE_ADMIN.
 */
@Getter
public class CurrentUser extends User {

    private final UserMaster user;

    public CurrentUser(UserMaster user) {
        super(user.getLoginId(), user.getPasswordHash(),
                AuthorityUtils.createAuthorityList("ROLE_" + user.getRole().getRoleName()));
        this.user = user;
    }
}
