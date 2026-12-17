package uz.mylive.planner.files.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.mylive.planner.files.application.S3Presigner;
import uz.mylive.planner.shared.config.AppProperties;
import uz.mylive.planner.shared.domain.UuidV7;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;
import uz.mylive.planner.shared.security.CurrentUser;

import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Hands out a short-lived, signed upload URL. The signature binds the method, the object key under
 * the caller's own prefix, the content type and the exact size, so a client can upload only what it
 * declared, only to its own folder, and only for ten minutes.
 */
@RestController
@RequestMapping("/api/v1/files")
public class FileController {

    static final long EXPIRES_SECONDS = 600;
    static final Map<String, Long> MAX_BYTES_BY_PURPOSE = Map.of(
            "avatar", 5L * 1024 * 1024,
            "attachment", 10L * 1024 * 1024);
    static final Map<String, String> EXTENSION_BY_TYPE = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp");

    private final AppProperties props;

    public FileController(AppProperties props) {
        this.props = props;
    }

    public record PresignRequest(@NotBlank String purpose, @NotBlank String contentType, @NotNull Long sizeBytes) {}

    public record PresignResponse(UUID fileId, String objectKey, String uploadUrl, String method,
                                  Map<String, String> requiredHeaders, Instant expiresAt) {}

    @PostMapping("/presign")
    public PresignResponse presign(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PresignRequest req) {
        AppProperties.Storage storage = props.storage();
        if (storage == null || !storage.configured()) {
            throw new ApiException(ErrorCode.FEATURE_UNAVAILABLE, "File storage is not configured");
        }
        String purpose = req.purpose().trim().toLowerCase(Locale.ROOT);
        Long maxBytes = MAX_BYTES_BY_PURPOSE.get(purpose);
        if (maxBytes == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "purpose: allowed values are " + MAX_BYTES_BY_PURPOSE.keySet());
        }
        String contentType = req.contentType().trim().toLowerCase(Locale.ROOT);
        String ext = EXTENSION_BY_TYPE.get(contentType);
        if (ext == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "contentType: allowed values are " + EXTENSION_BY_TYPE.keySet());
        }
        if (req.sizeBytes() <= 0 || req.sizeBytes() > maxBytes) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "sizeBytes: must be between 1 and " + maxBytes);
        }

        UUID userId = CurrentUser.id(jwt);
        UUID fileId = UuidV7.generate();
        String objectKey = userId + "/" + purpose + "/" + fileId + "." + ext;
        Map<String, String> headers = Map.of(
                "content-type", contentType,
                "content-length", Long.toString(req.sizeBytes()));
        Instant now = Instant.now();
        String url = new S3Presigner(storage.minioAccessKey(), storage.minioSecretKey(), storage.region())
                .presign("PUT", stripTrailingSlash(storage.minioEndpoint()), "/" + storage.minioBucket() + "/" + objectKey,
                        headers, now, EXPIRES_SECONDS);
        return new PresignResponse(fileId, objectKey, url, "PUT",
                Map.of("Content-Type", contentType, "Content-Length", Long.toString(req.sizeBytes())),
                now.plusSeconds(EXPIRES_SECONDS));
    }

    private static String stripTrailingSlash(String s) {
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
}
