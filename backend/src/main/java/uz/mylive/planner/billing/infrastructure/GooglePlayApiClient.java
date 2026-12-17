package uz.mylive.planner.billing.infrastructure;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import uz.mylive.planner.billing.application.BillingProperties;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

/**
 * Google Play Developer API client authenticated with a service account (OAuth 2.0 JWT bearer grant).
 * Configured by {@code app.billing.google-play.package-name} and the service account JSON key
 * ({@code GOOGLE_PLAY_SERVICE_ACCOUNT_JSON_BASE64}); without both it reports itself unconfigured.
 */
@Component
public class GooglePlayApiClient implements GooglePlayClient {

    private static final String SCOPE = "https://www.googleapis.com/auth/androidpublisher";
    private static final String TOKEN_URI = "https://oauth2.googleapis.com/token";
    private static final String API = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/";

    private final String packageName;
    private final String clientEmail;
    private final PrivateKey privateKey;
    private final RestClient http = RestClient.create();
    private final ObjectMapper json;

    private volatile String accessToken;
    private volatile Instant accessTokenExpiry = Instant.EPOCH;

    public GooglePlayApiClient(BillingProperties props, ObjectMapper json) {
        this.json = json;
        BillingProperties.GooglePlay cfg = props.googlePlay();
        String encoded = cfg.serviceAccountJsonBase64();
        if (isBlank(cfg.packageName()) || isBlank(encoded)) {
            this.packageName = null;
            this.clientEmail = null;
            this.privateKey = null;
            return;
        }
        try {
            JsonNode sa = json.readTree(new String(Base64.getDecoder().decode(encoded.trim()), StandardCharsets.UTF_8));
            this.packageName = cfg.packageName();
            this.clientEmail = sa.get("client_email").asText();
            String pem = sa.get("private_key").asText()
                    .replaceAll("-----(BEGIN|END) PRIVATE KEY-----", "").replaceAll("\\s", "");
            this.privateKey = KeyFactory.getInstance("RSA")
                    .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(pem)));
        } catch (Exception ex) {
            throw new IllegalStateException("GOOGLE_PLAY_SERVICE_ACCOUNT_JSON_BASE64 is not a valid service account key", ex);
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    @Override
    public boolean isConfigured() {
        return privateKey != null;
    }

    @Override
    public PlaySubscription getSubscription(String purchaseToken) {
        JsonNode body;
        try {
            body = http.get()
                    .uri(API + "{pkg}/purchases/subscriptionsv2/tokens/{token}", packageName, purchaseToken)
                    .header("Authorization", "Bearer " + token())
                    .retrieve()
                    .body(JsonNode.class);
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode().isSameCodeAs(HttpStatusCode.valueOf(404))
                    || ex.getStatusCode().isSameCodeAs(HttpStatusCode.valueOf(400))
                    || ex.getStatusCode().isSameCodeAs(HttpStatusCode.valueOf(410))) {
                return null;
            }
            throw ex;
        }
        return parse(body);
    }

    static PlaySubscription parse(JsonNode body) {
        if (body == null) {
            return null;
        }
        JsonNode item = body.path("lineItems").path(0);
        String expiry = item.path("expiryTime").asText(null);
        return new PlaySubscription(
                body.path("subscriptionState").asText(""),
                item.path("productId").asText(null),
                expiry == null ? null : Instant.parse(expiry),
                "ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED".equals(body.path("acknowledgementState").asText()),
                body.path("linkedPurchaseToken").asText(null),
                body.has("testPurchase"));
    }

    @Override
    public void acknowledge(String productId, String purchaseToken) {
        http.post()
                .uri(API + "{pkg}/purchases/subscriptions/{sub}/tokens/{token}:acknowledge", packageName, productId, purchaseToken)
                .header("Authorization", "Bearer " + token())
                .contentType(MediaType.APPLICATION_JSON)
                .body("{}")
                .retrieve()
                .toBodilessEntity();
    }

    private synchronized String token() {
        Instant now = Instant.now();
        if (accessToken != null && now.isBefore(accessTokenExpiry.minusSeconds(60))) {
            return accessToken;
        }
        try {
            JWTClaimsSet claims = new JWTClaimsSet.Builder()
                    .issuer(clientEmail)
                    .audience(TOKEN_URI)
                    .claim("scope", SCOPE)
                    .issueTime(Date.from(now))
                    .expirationTime(Date.from(now.plusSeconds(3600)))
                    .build();
            SignedJWT assertion = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
            assertion.sign(new RSASSASigner(privateKey));
            var form = new LinkedMultiValueMap<String, String>();
            form.add("grant_type", "urn:ietf:params:oauth:grant-type:jwt-bearer");
            form.add("assertion", assertion.serialize());
            JsonNode res = http.post().uri(TOKEN_URI)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(JsonNode.class);
            accessToken = res.get("access_token").asText();
            accessTokenExpiry = now.plusSeconds(res.path("expires_in").asLong(3600));
            return accessToken;
        } catch (Exception ex) {
            throw new IllegalStateException("Could not get a Google Play API access token", ex);
        }
    }
}
