package uz.mylive.planner.profile.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.mylive.planner.profile.application.ProfileService;
import uz.mylive.planner.profile.domain.LifeArea;
import uz.mylive.planner.profile.domain.LifeDashboardScore;
import uz.mylive.planner.profile.domain.LifeWheelScore;
import uz.mylive.planner.profile.domain.MissionStatement;
import uz.mylive.planner.profile.domain.UserProfile;
import uz.mylive.planner.profile.domain.UserRole;
import uz.mylive.planner.shared.security.CurrentUser;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/me")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    public UserProfile getMe(@AuthenticationPrincipal Jwt jwt) {
        return profileService.getOrCreateProfile(CurrentUser.id(jwt));
    }

    @PatchMapping
    public UserProfile patchMe(@AuthenticationPrincipal Jwt jwt, @RequestBody ProfileService.ProfilePatch patch) {
        return profileService.updateProfile(CurrentUser.id(jwt), patch);
    }

    @GetMapping("/life-areas")
    public List<LifeArea> getLifeAreas(@AuthenticationPrincipal Jwt jwt) {
        return profileService.getLifeAreas(CurrentUser.id(jwt));
    }

    @PutMapping("/life-areas")
    public List<LifeArea> putLifeAreas(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody List<ProfileService.LifeAreaInput> areas
    ) {
        return profileService.replaceLifeAreas(CurrentUser.id(jwt), areas);
    }

    public record WheelRequest(@NotNull List<ProfileService.WheelEntryInput> entries) {}

    @PostMapping("/life-wheel")
    public List<LifeWheelScore> postLifeWheel(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody WheelRequest request
    ) {
        return profileService.recordLifeWheel(CurrentUser.id(jwt), request.entries());
    }

    @GetMapping("/life-wheel")
    public List<LifeWheelScore> getLifeWheel(@AuthenticationPrincipal Jwt jwt) {
        return profileService.getLifeWheelHistory(CurrentUser.id(jwt));
    }

    @GetMapping("/roles")
    public List<UserRole> getRoles(@AuthenticationPrincipal Jwt jwt) {
        return profileService.getRoles(CurrentUser.id(jwt));
    }

    @PutMapping("/roles")
    public List<UserRole> putRoles(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody List<ProfileService.RoleInput> roles
    ) {
        return profileService.replaceRoles(CurrentUser.id(jwt), roles);
    }

    public record DashboardRequest(
            @Min(0) @Max(100) int health,
            @Min(0) @Max(100) int work,
            @Min(0) @Max(100) int play,
            @Min(0) @Max(100) int love
    ) {}

    @PostMapping("/dashboard")
    public LifeDashboardScore postDashboard(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody DashboardRequest req
    ) {
        return profileService.recordLifeDashboard(
                CurrentUser.id(jwt), req.health(), req.work(), req.play(), req.love());
    }

    @GetMapping("/dashboard")
    public List<LifeDashboardScore> getDashboard(@AuthenticationPrincipal Jwt jwt) {
        return profileService.getLifeDashboardHistory(CurrentUser.id(jwt));
    }

    public record MissionRequest(
            @NotBlank String text,
            List<String> coreValues,
            String reflectionNotes
    ) {}

    @GetMapping("/mission")
    public MissionStatement getMission(@AuthenticationPrincipal Jwt jwt) {
        return profileService.getLatestMission(CurrentUser.id(jwt));
    }

    @PutMapping("/mission")
    public MissionStatement putMission(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody MissionRequest req
    ) {
        return profileService.saveMission(
                CurrentUser.id(jwt), req.text(), req.coreValues(), req.reflectionNotes());
    }
}
