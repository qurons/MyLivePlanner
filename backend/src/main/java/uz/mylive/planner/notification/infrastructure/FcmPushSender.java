package uz.mylive.planner.notification.infrastructure;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import uz.mylive.planner.notification.application.PushSender;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Firebase Cloud Messaging HTTP v1, authenticated with a service account (JWT bearer grant).
 * Configured by {@code FCM_SERVICE_ACCOUNT_JSON_BASE64}; without it pushes are not sent.
 */
@Component
public class FcmPushSender implements PushSender {

    private static final Logger log = LoggerFactory.getLogger(FcmPushSender.class);
    private static final String SCOPE = "https://www.googleapis.com/auth/firebase.messaging";
    private static final String TOKEN_URI = "https://oauth2.googleapis.com/token";

    private final String projectId;
    private final String clientEmail;
    private final PrivateKey privateKey;
    private final RestClient http;
    private final ObjectMapper json;

    private volatile String accessToken;
    private volatile Instant accessTokenExpiry = Instant.EPOCH;

    @org.springframework.beans.factory.annotation.Autowired
    public FcmPushSender(@Value("${app.push.fcm-service-account-json-base64:}") String encoded, ObjectMapper json) {
        this(encoded, json, RestClient.create());
    }

    FcmPushSender(String encoded, ObjectMapper json, RestClient http) {
        this.json = json;
        this.http = http;
        if (encoded == null || encoded.isBlank()) {
            projectId = null;
            clientEmail = null;
            privateKey = null;
            return;
        }
        try {
            JsonNode sa = json.readTree(new String(Base64.getDecoder().decode(encoded.trim()), StandardCharsets.UTF_8));
            projectId = sa.get("project_id").asText();
            clientEmail = sa.get("client_email").asText();
            String pem = sa.get("private_key").asText()
                    .replaceAll("-----(BEGIN|END) PRIVATE KEY-----", "").replaceAll("\\s", "");
            privateKey = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(pem)));
        } catch (Exception ex) {
            throw new IllegalStateException("FCM_SERVICE_ACCOUNT_JSON_BASE64 is not a valid service account key", ex);
        }
    }

    @Override
    public boolean isConfigured() {
        return privateKey != null;
    }

    @Override
    public Result send(String deviceToken, String title, String body, Map<String, String> data) {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("token", deviceToken);
        message.put("notification", Map.of("title", title, "body", body));
        if (data != null && !data.isEmpty()) message.put("data", data);
        message.put("android", Map.of("priority", "NORMAL"));
        try {
            http.post()
                    .uri("https://fcm.googleapis.com/v1/projects/{p}/messages:send", projectId)
                    .header("Authorization", "Bearer " + token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(json.writeValueAsString(Map.of("message", message)))
                    .retrieve()
                    .toBodilessEntity();
            return Result.SENT;
        } catch (HttpClientErrorException ex) {
            if (isUnregistered(ex.getStatusCode().value(), ex.getResponseBodyAsString())) return Result.UNREGISTERED;
            log.warn("FCM send rejected: status {}", ex.getStatusCode().value());
            return Result.FAILED;
        } catch (RuntimeException ex) {
            log.warn("FCM send failed: {}", ex.getClass().getSimpleName());
            return Result.FAILED;
        }
    }

    /** FCM says a token is dead with 404 UNREGISTERED, or 400 INVALID_ARGUMENT naming the token. */
    static boolean isUnregistered(int status, String body) {
        String b = body == null ? "" : body;
        return status == 404 || (status == 400 && b.contains("registration token"));
    }

    private synchronized String token() {
        Instant now = Instant.now();
        if (accessToken != null && now.isBefore(accessTokenExpiry.minusSeconds(60))) return accessToken;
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
            throw new IllegalStateException("Could not get an FCM access token", ex);
        }
    }
}
