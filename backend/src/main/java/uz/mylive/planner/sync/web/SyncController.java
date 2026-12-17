package uz.mylive.planner.sync.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import uz.mylive.planner.shared.security.CurrentUser;
import uz.mylive.planner.sync.application.SyncService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/sync")
public class SyncController {

    private final SyncService syncService;

    public SyncController(SyncService syncService) {
        this.syncService = syncService;
    }

    public record PushRequest(UUID deviceId, @NotNull List<SyncService.SyncItem> changes) {}

    @PostMapping("/push")
    public SyncService.PushResponse push(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PushRequest req) {
        return syncService.push(CurrentUser.id(jwt), req.changes());
    }

    @GetMapping("/pull")
    public SyncService.PullResponse pull(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") long cursor,
            @RequestParam(defaultValue = "100") int limit
    ) {
        return syncService.pull(CurrentUser.id(jwt), cursor, limit);
    }
}
