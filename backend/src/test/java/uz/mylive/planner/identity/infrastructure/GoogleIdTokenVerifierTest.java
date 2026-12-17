package uz.mylive.planner.identity.infrastructure;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GoogleIdTokenVerifierTest {

    private static final String CLIENT_ID = "123-android.apps.googleusercontent.com";
    private static KeyPair googleKey;
    private static KeyPair attackerKey;

    @BeforeAll
    static void keys() throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        googleKey = gen.generateKeyPair();
        attackerKey = gen.generateKeyPair();
    }

    private static GoogleIdTokenVerifier verifier(List<String> clientIds) {
        return new GoogleIdTokenVerifier(clientIds,
                NimbusJwtDecoder.withPublicKey((RSAPublicKey) googleKey.getPublic()).build());
    }

    private static String token(KeyPair key, String iss, String aud, Instant exp, String sub) throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(iss).audience(aud).subject(sub)
                .issueTime(Date.from(Instant.now().minusSeconds(10)))
                .expirationTime(Date.from(exp))
                .claim("email", "user@example.com").claim("email_verified", true)
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
        jwt.sign(new RSASSASigner(key.getPrivate()));
        return jwt.serialize();
    }

    private static Instant future() {
        return Instant.now().plusSeconds(600);
    }

    @Test
    void acceptsValidTokenAndUsesVerifiedSubject() throws Exception {
        var identity = verifier(List.of(CLIENT_ID))
                .verify(token(googleKey, "https://accounts.google.com", CLIENT_ID, future(), "1098765"));
        assertThat(identity.subject()).isEqualTo("1098765");
        assertThat(identity.email()).isEqualTo("user@example.com");
        assertThat(identity.emailVerified()).isTrue();
    }

    @Test
    void rejectsArbitraryString() {
        assertThatThrownBy(() -> verifier(List.of(CLIENT_ID)).verify("not-a-token"))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    void rejectsForgedSignature() throws Exception {
        String forged = token(attackerKey, "accounts.google.com", CLIENT_ID, future(), "victim");
        assertThatThrownBy(() -> verifier(List.of(CLIENT_ID)).verify(forged)).isInstanceOf(ApiException.class);
    }

    @Test
    void rejectsWrongAudience() throws Exception {
        String other = token(googleKey, "accounts.google.com", "someone-elses-app", future(), "1");
        assertThatThrownBy(() -> verifier(List.of(CLIENT_ID)).verify(other)).isInstanceOf(ApiException.class);
    }

    @Test
    void rejectsWrongIssuer() throws Exception {
        String other = token(googleKey, "https://evil.example", CLIENT_ID, future(), "1");
        assertThatThrownBy(() -> verifier(List.of(CLIENT_ID)).verify(other)).isInstanceOf(ApiException.class);
    }

    @Test
    void rejectsExpiredToken() throws Exception {
        String expired = token(googleKey, "accounts.google.com", CLIENT_ID, Instant.now().minusSeconds(3600), "1");
        assertThatThrownBy(() -> verifier(List.of(CLIENT_ID)).verify(expired)).isInstanceOf(ApiException.class);
    }

    @Test
    void refusesWhenNoClientIdConfigured() throws Exception {
        String valid = token(googleKey, "accounts.google.com", CLIENT_ID, future(), "1");
        assertThatThrownBy(() -> verifier(List.of()).verify(valid))
                .extracting(e -> ((ApiException) e).getErrorCode()).isEqualTo(ErrorCode.FEATURE_UNAVAILABLE);
    }
}
