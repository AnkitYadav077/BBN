package D.A.P.ERP.security;

import D.A.P.ERP.entity.core.CurrentUser;
import org.springframework.security.authentication.AbstractAuthenticationToken;

/**
 * Authentication placed in the SecurityContext after a valid JWT is read.
 */
public class JwtAuthenticationToken extends AbstractAuthenticationToken {

    private final CurrentUser principal;

    public JwtAuthenticationToken(CurrentUser principal) {
        super(principal.getAuthorities());
        this.principal = principal;
        super.setAuthenticated(true);
    }

    @Override
    public CurrentUser getPrincipal() {
        return principal;
    }

    // the token itself is not kept after authentication
    @Override
    public Object getCredentials() {
        return null;
    }

    @Override
    public String toString() {
        return "JwtAuthenticationToken{principal=" + principal.getUsername() + "}";
    }
}
