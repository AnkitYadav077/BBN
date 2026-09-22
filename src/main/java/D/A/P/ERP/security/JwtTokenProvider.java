package D.A.P.ERP.security;

import D.A.P.ERP.config.AuthProperties;
import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.utils.EncoderDecoder;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;

/**
 * Creates and reads access tokens. A token is a signed JWT (subject = login id)
 * that is then encrypted with {@link EncoderDecoder}.
 */
@Component
public class JwtTokenProvider {

    private final SecretKey signingKey;
    private final AuthProperties authProperties;
    private final EncoderDecoder encoderDecoder;

    public JwtTokenProvider(AuthProperties authProperties, EncoderDecoder encoderDecoder) {
        this.signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(authProperties.jwtSecret()));
        this.authProperties = authProperties;
        this.encoderDecoder = encoderDecoder;
    }

    public String generateToken(UserMaster user) {
        Instant now = Instant.now();

        String jwt = Jwts.builder()
                .subject(user.getLoginId())
                .claim("uid", user.getUid())
                .claim("role", user.getRole().getRoleName())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(authProperties.tokenValidity())))
                .signWith(signingKey)
                .compact();

        return encoderDecoder.encryptUsingSecretKey(jwt);
    }

    /**
     * @throws JwtException             if the signature is invalid or the token has expired
     * @throws IllegalArgumentException if the token cannot be decrypted
     */
    public TokenClaims parse(String token) {
        String jwt = encoderDecoder.decryptUsingSecretKey(token);

        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(jwt)
                .getPayload();

        return new TokenClaims(claims.getSubject(), claims.get("uid", String.class),
                claims.getIssuedAt().toInstant());
    }

    public long getTokenValiditySeconds() {
        return authProperties.tokenValidity().toSeconds();
    }
}
