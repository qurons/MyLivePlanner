package uz.mylive.planner.identity.application;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import uz.mylive.planner.identity.domain.User;
import uz.mylive.planner.shared.config.AppProperties;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

@Service
public class JwtTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private final JwtEncoder jwtEncoder;
    private final AppProperties appProperties;

    public JwtTokenService(JwtEncoder jwtEncoder, AppProperties appProperties) {
        this.jwtEncoder = jwtEncoder;
        this.appProperties = appProperties;
    }

    public String issueAccessToken(User user) {
        Instant now = Instant.now();
        long ttl = appProperties.security().jwt().accessTtlSeconds();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(appProperties.security().jwt().issuer())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(ttl))
                .subject(user.getId().toString())
                .claim("plan", user.getPlan().name())
                .claim("provider", user.getAuthProvider().name())
                .claim("authorities", List.of("ROLE_USER"))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    public String generateOpaqueRefreshToken() {
        byte[] bytes = new byte[48];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception ex) {
            throw new IllegalStateException("Token hashing failed", ex);
        }
    }

    public long accessTtlSeconds() {
        return appProperties.security().jwt().accessTtlSeconds();
    }

    public long refreshTtlDays() {
        return appProperties.security().jwt().refreshTtlDays();
    }
}
