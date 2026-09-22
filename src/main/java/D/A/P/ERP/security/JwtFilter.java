package D.A.P.ERP.security;

import D.A.P.ERP.config.AuthProperties;
import D.A.P.ERP.entity.core.CurrentUser;
import D.A.P.ERP.logging.RequestLoggingFilter;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Reads "Authorization: Bearer &lt;token&gt;" on /api/** requests and puts the user in the SecurityContext.
 * It never rejects a request itself: SecurityConfig returns 401 when /api/** has no authentication.
 * Not a Spring bean on purpose, so Boot does not register it a second time as a plain servlet filter.
 */
@Slf4j
@RequiredArgsConstructor
public class JwtFilter extends OncePerRequestFilter {

    public static final String AUTH_ERROR_ATTRIBUTE = "authError";
    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthProperties authProperties;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuthCacheProvider authCacheProvider;
    private final CurrentUserDetailsService currentUserDetailsService;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(authProperties.apiPrefix() + "/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            chain.doFilter(request, response);
            return;
        }

        try {
            TokenClaims claims = jwtTokenProvider.parse(authHeader.substring(BEARER_PREFIX.length()));
            JwtAuthenticationToken authentication = loadAuthentication(claims.loginId());
            rejectIfNotSameUser(claims, authentication.getPrincipal());
            rejectIfIssuedBeforePasswordChange(claims, authentication.getPrincipal());

            SecurityContextHolder.getContext().setAuthentication(authentication);
            RequestLoggingFilter.setUser(claims.loginId());
        } catch (JwtException | IllegalArgumentException | UsernameNotFoundException e) {
            log.warn("Rejected token for {}: {}", request.getRequestURI(), e.getMessage());
            SecurityContextHolder.clearContext();
            request.setAttribute(AUTH_ERROR_ATTRIBUTE, "Invalid or expired token");
        }

        chain.doFilter(request, response);
    }

    private JwtAuthenticationToken loadAuthentication(String loginId) {
        JwtAuthenticationToken cached = authCacheProvider.get(loginId);
        if (cached != null) {
            return cached;
        }

        log.debug("User {} not found in auth cache, loading from database", loginId);
        CurrentUser currentUser = currentUserDetailsService.loadUserByUsername(loginId);
        JwtAuthenticationToken authentication = new JwtAuthenticationToken(currentUser);
        authCacheProvider.put(loginId, authentication);

        return authentication;
    }

    // a login id can be changed and later reused by someone else: the token must still point at the same user
    private void rejectIfNotSameUser(TokenClaims claims, CurrentUser currentUser) {
        if (!currentUser.getUser().getUid().equals(claims.uid())) {
            throw new JwtException("Token login id now belongs to a different user");
        }
    }

    // a password change logs the user out everywhere: older tokens stop working
    private void rejectIfIssuedBeforePasswordChange(TokenClaims claims, CurrentUser currentUser) {
        Instant passwordChangedAt = currentUser.getUser().getPasswordChangedAt();
        // token issue time has only second precision
        if (passwordChangedAt != null
                && claims.issuedAt().isBefore(passwordChangedAt.truncatedTo(ChronoUnit.SECONDS))) {
            throw new JwtException("Token was issued before the last password change");
        }
    }
}
