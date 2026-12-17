package uz.mylive.planner.identity.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.mylive.planner.identity.application.IdentityService;
import uz.mylive.planner.identity.infrastructure.GoogleIdTokenVerifier;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;
import uz.mylive.planner.shared.ratelimit.RateLimiter;
import uz.mylive.planner.shared.security.CurrentUser;

import java.time.Duration;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class AuthController {

    private static final Duration HOUR = Duration.ofHours(1);
    static final int OTP_REQUESTS_PER_IP_PER_HOUR = 20;
    static final int OTP_VERIFIES_PER_IP_PER_HOUR = 30;
    static final int GUESTS_PER_IP_PER_HOUR = 10;

    private final IdentityService identityService;
    private final GoogleIdTokenVerifier googleIdTokenVerifier;
    private final RateLimiter rateLimiter;
    private final boolean otpEnabled;

    public AuthController(IdentityService identityService, GoogleIdTokenVerifier googleIdTokenVerifier,
                          RateLimiter rateLimiter,
                          @org.springframework.beans.factory.annotation.Value("${app.auth.otp-enabled:false}") boolean otpEnabled) {
        this.identityService = identityService;
        this.googleIdTokenVerifier = googleIdTokenVerifier;
        this.rateLimiter = rateLimiter;
        this.otpEnabled = otpEnabled;
    }

    /** Phone login stays off until an SMS provider is connected (planned for a later version). */
    private void requireOtpEnabled() {
        if (!otpEnabled) {
            throw new ApiException(ErrorCode.FEATURE_UNAVAILABLE, "Phone sign-in is not available yet");
        }
    }

    public record OtpRequest(@NotBlank String phone) {}

    public record OtpVerifyRequest(
            @NotBlank String phone,
            @NotBlank String code,
            String platform,
            String deviceName
    ) {}

    public record GoogleLoginRequest(
            @NotBlank String idToken,
            String platform,
            String deviceName
    ) {}

    public record GuestLoginRequest(String platform, String deviceName) {}

    public record RefreshRequest(@NotBlank String refreshToken) {}

    public record LogoutRequest(String refreshToken) {}

    public record RegisterDeviceRequest(
            @NotBlank String platform,
            String deviceName,
            @NotBlank String fcmToken,
            String appVersion
    ) {}

    @PostMapping("/auth/otp/request")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, Object> requestOtp(@Valid @RequestBody OtpRequest request, HttpServletRequest http) {
        requireOtpEnabled();
        rateLimiter.hit("otp-request-ip", http.getRemoteAddr(), OTP_REQUESTS_PER_IP_PER_HOUR, HOUR, ErrorCode.OTP_RATE_LIMITED);
        identityService.requestOtp(request.phone());
        return Map.of("sent", true, "ttlSeconds", 120);
    }

    @PostMapping("/auth/otp/verify")
    public IdentityService.AuthTokens verifyOtp(
            @Valid @RequestBody OtpVerifyRequest request,
            @RequestHeader(value = "Accept-Language", defaultValue = "uz-Latn") String locale,
            HttpServletRequest http
    ) {
        requireOtpEnabled();
        rateLimiter.hit("otp-verify-ip", http.getRemoteAddr(), OTP_VERIFIES_PER_IP_PER_HOUR, HOUR, ErrorCode.RATE_LIMITED);
        return identityService.verifyOtp(
                request.phone(), request.code(), request.platform(), request.deviceName(), locale);
    }

    @PostMapping("/auth/google")
    public IdentityService.AuthTokens googleLogin(
            @Valid @RequestBody GoogleLoginRequest request,
            @RequestHeader(value = "Accept-Language", defaultValue = "uz-Latn") String locale
    ) {
        GoogleIdTokenVerifier.GoogleIdentity google = googleIdTokenVerifier.verify(request.idToken());
        String email = google.emailVerified() ? google.email() : null;
        return identityService.loginWithGoogle(
                "google:" + google.subject(), email, request.platform(), request.deviceName(), locale);
    }

    @PostMapping("/auth/guest")
    public IdentityService.AuthTokens guestLogin(
            @RequestBody(required = false) GuestLoginRequest request,
            @RequestHeader(value = "Accept-Language", defaultValue = "uz-Latn") String locale,
            HttpServletRequest http
    ) {
        rateLimiter.hit("guest-ip", http.getRemoteAddr(), GUESTS_PER_IP_PER_HOUR, HOUR, ErrorCode.RATE_LIMITED);
        String platform = request != null ? request.platform() : "ANDROID";
        String deviceName = request != null ? request.deviceName() : "Guest Device";
        return identityService.createGuestSession(platform, deviceName, locale);
    }

    @PostMapping("/auth/refresh")
    public IdentityService.AuthTokens refresh(@Valid @RequestBody RefreshRequest request) {
        return identityService.refresh(request.refreshToken());
    }

    @PostMapping("/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@AuthenticationPrincipal Jwt jwt, @RequestBody(required = false) LogoutRequest request) {
        UUID userId = CurrentUser.id(jwt);
        identityService.logout(userId, request != null ? request.refreshToken() : null);
    }

    @PostMapping("/devices")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> registerDevice(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody RegisterDeviceRequest request
    ) {
        UUID userId = CurrentUser.id(jwt);
        var device = identityService.registerDevice(
                userId, request.platform(), request.deviceName(), request.fcmToken(), request.appVersion());
        return Map.of("deviceId", device.getId());
    }

    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(@AuthenticationPrincipal Jwt jwt) {
        identityService.requestAccountDeletion(CurrentUser.id(jwt));
    }
}
