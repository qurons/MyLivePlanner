package uz.mylive.planner.identity.infrastructure;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import uz.mylive.planner.shared.config.AppProperties;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;

import java.util.List;
import java.util.Set;

/**
 * Verifies Google Sign-In ID tokens: RS256 signature against Google's JWKS, issuer,
 * audience (one of the configured OAuth client IDs) and expiry. The Google account id
 * is taken from the verified {@code sub} claim, never from client input.
 */
@Component
public class GoogleIdTokenVerifier {

    static final String GOOGLE_JWKS_URI = "https://www.googleapis.com/oauth2/v3/certs";
    static final Set<String> GOOGLE_ISSUERS = Set.of("accounts.google.com", "https://accounts.google.com");

    public record GoogleIdentity(String subject, String email, boolean emailVerified) {}

    private final List<String> clientIds;
    private final JwtDecoder decoder;

    @Autowired
    public GoogleIdTokenVerifier(AppProperties props) {
        this(props.security().googleClientIds(),
                NimbusJwtDecoder.withJwkSetUri(GOOGLE_JWKS_URI).build());
    }

    GoogleIdTokenVerifier(List<String> clientIds, JwtDecoder decoder) {
        this.clientIds = clientIds == null ? List.of()
                : clientIds.stream().map(String::trim).filter(s -> !s.isEmpty()).toList();
        this.decoder = decoder;
        if (decoder instanceof NimbusJwtDecoder nimbus) {
            nimbus.setJwtValidator(validator(this.clientIds));
        }
    }

    static OAuth2TokenValidator<Jwt> validator(List<String> clientIds) {
        OAuth2TokenValidator<Jwt> issuer = jwt -> GOOGLE_ISSUERS.contains(String.valueOf(jwt.getClaims().get("iss")))
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Bad issuer", null));
        OAuth2TokenValidator<Jwt> audience = jwt -> jwt.getAudience() != null
                && jwt.getAudience().stream().anyMatch(clientIds::contains)
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Bad audience", null));
        return new DelegatingOAuth2TokenValidator<>(new JwtTimestampValidator(), issuer, audience);
    }

    public GoogleIdentity verify(String idToken) {
        if (clientIds.isEmpty()) {
            throw new ApiException(ErrorCode.FEATURE_UNAVAILABLE, "Google sign-in is not configured");
        }
        Jwt jwt;
        try {
            jwt = decoder.decode(idToken);
        } catch (JwtException ex) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "Invalid Google ID token");
        }
        String sub = jwt.getSubject();
        if (sub == null || sub.isBlank()) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "Invalid Google ID token");
        }
        Boolean verified = jwt.getClaim("email_verified") instanceof Boolean b ? b
                : "true".equalsIgnoreCase(jwt.getClaimAsString("email_verified"));
        return new GoogleIdentity(sub, jwt.getClaimAsString("email"), Boolean.TRUE.equals(verified));
    }
}
