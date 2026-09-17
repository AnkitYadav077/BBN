package D.A.P.ERP.security;

import D.A.P.ERP.config.AuthProperties;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Caches authenticated users by login id so the database is not queried on every request.
 * Entries expire after erp.auth.cache-expiry and are evicted when a user is updated or deleted.
 */
@Slf4j
@Component
public class AuthCacheProvider {

    private final Cache<String, JwtAuthenticationToken> authCache;

    public AuthCacheProvider(AuthProperties authProperties) {
        this.authCache = Caffeine.newBuilder()
                .maximumSize(authProperties.maxCacheEntries())
                .expireAfterWrite(authProperties.cacheExpiry())
                .build();
    }

    public JwtAuthenticationToken get(String loginId) {
        return authCache.getIfPresent(loginId);
    }

    public void put(String loginId, JwtAuthenticationToken authentication) {
        authCache.put(loginId, authentication);
    }

    public void evict(String loginId) {
        authCache.invalidate(loginId);
        log.debug("Auth cache evicted: loginId={}", loginId);
    }

    // used when a change affects many users at once, e.g. a role is renamed
    public void evictAll() {
        authCache.invalidateAll();
        log.debug("Auth cache cleared");
    }
}
