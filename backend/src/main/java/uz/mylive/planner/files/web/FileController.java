package uz.mylive.planner.files.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.mylive.planner.shared.config.AppProperties;
import uz.mylive.planner.shared.domain.UuidV7;
import uz.mylive.planner.shared.security.CurrentUser;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/files")
public class FileController {

    private final AppProperties props;

    public FileController(AppProperties props) {
        this.props = props;
    }

    public record PresignRequest(@NotBlank String purpose, @NotBlank String contentType) {}
    public record PresignResponse(UUID fileId, String objectKey, String uploadUrl, String bucket) {}

    @PostMapping("/presign")
    public PresignResponse presign(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PresignRequest req) {
        UUID userId = CurrentUser.id(jwt);
        UUID fileId = UuidV7.generate();
        String ext = req.contentType().contains("png") ? "png" : "jpg";
        String objectKey = userId + "/" + req.purpose().toLowerCase() + "/" + fileId + "." + ext;
        String url = props.storage().minioEndpoint() + "/" + props.storage().minioBucket() + "/" + objectKey;
        return new PresignResponse(fileId, objectKey, url, props.storage().minioBucket());
    }
}
