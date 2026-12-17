package uz.mylive.planner.admin.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Component;
import uz.mylive.planner.shared.config.AppProperties;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Admin session tokens: signed with their own key (never the user token key) and scoped to the
 * {@value #AUDIENCE} audience, so a user token can never act as an admin token and vice versa.
 */
@Component
public class AdminSessionTokens {

    public static final String AUDIENCE = "mlp-admin";
    public static final String COOKIE = "mlp_admin";
    public static final String AUTHORITY_ADMIN = "ROLE_ADMIN";
    /** Granted only after TOTP (or when MFA is switched off); every admin action needs it. */
    public static final String AUTHORITY_MFA = "ADMIN_MFA";
    static final Duration TTL = Duration.ofHours(8);
    public static final long TTL_SECONDS = TTL.toSeconds();

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final String issuer;

    public AdminSessionTokens(AppProperties props) {
        String secret = props.admin().jwtSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("app.admin.jwt-secret (ADMIN_JWT_SECRET) must be at least 32 bytes");
        }
        SecretKey key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.issuer = props.security().jwt().issuer();
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        NimbusJwtDecoder d = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        d.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuer),
                jwt -> jwt.getAudience() != null && jwt.getAudience().contains(AUDIENCE)
                        ? OAuth2TokenValidatorResult.success()
                        : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Not an admin token", null))));
        this.decoder = d;
    }

    public String issue(UUID adminId, boolean mfaPassed) {
        Instant now = Instant.now();
        List<String> authorities = new ArrayList<>(List.of(AUTHORITY_ADMIN));
        if (mfaPassed) authorities.add(AUTHORITY_MFA);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .audience(List.of(AUDIENCE))
                .issuedAt(now)
                .expiresAt(now.plus(TTL))
                .subject(adminId.toString())
                .claim("authorities", authorities)
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    public JwtDecoder decoder() {
        return decoder;
    }
}
