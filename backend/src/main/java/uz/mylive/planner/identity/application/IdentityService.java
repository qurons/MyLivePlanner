package uz.mylive.planner.identity.application;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.mylive.planner.identity.api.IdentityApi;
import uz.mylive.planner.identity.api.UserCreatedEvent;
import uz.mylive.planner.identity.domain.RefreshToken;
import uz.mylive.planner.identity.domain.User;
import uz.mylive.planner.identity.domain.UserDevice;
import uz.mylive.planner.identity.infrastructure.OtpService;
import uz.mylive.planner.identity.infrastructure.RefreshTokenRepository;
import uz.mylive.planner.identity.infrastructure.UserDeviceRepository;
import uz.mylive.planner.identity.infrastructure.UserRepository;
import uz.mylive.planner.shared.domain.UuidV7;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class IdentityService implements IdentityApi {

    public record AuthTokens(
            String accessToken,
            String refreshToken,
            long expiresInSeconds,
            UUID userId,
            boolean isNewUser,
            String plan
    ) {
    }

    private final UserRepository userRepository;
    private final UserDeviceRepository deviceRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final OtpService otpService;
    private final JwtTokenService jwtTokenService;
    private final ApplicationEventPublisher eventPublisher;

    public IdentityService(
            UserRepository userRepository,
            UserDeviceRepository deviceRepository,
            RefreshTokenRepository refreshTokenRepository,
            OtpService otpService,
            JwtTokenService jwtTokenService,
            ApplicationEventPublisher eventPublisher
    ) {
        this.userRepository = userRepository;
        this.deviceRepository = deviceRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.otpService = otpService;
        this.jwtTokenService = jwtTokenService;
        this.eventPublisher = eventPublisher;
    }

    public String requestOtp(String rawPhone) {
        String phone = normalizePhone(rawPhone);
        return otpService.requestOtp(phone);
    }

    @Transactional
    public AuthTokens verifyOtp(String rawPhone, String code, String platform, String deviceName, String locale) {
        String phone = normalizePhone(rawPhone);
        otpService.verifyOtp(phone, code);

        Optional<User> existing = userRepository.findByPhoneAndDeletedAtIsNull(phone);
        boolean isNew = existing.isEmpty();
        User user = existing.orElseGet(() -> createUser(phone, null, User.AuthProvider.PHONE_OTP, null, locale));
        ensureNotBlocked(user);

        UserDevice device = registerOrTouchDevice(user.getId(), platform, deviceName, null, null);
        return issueTokenPair(user, device.getId(), null, isNew);
    }

    @Transactional
    public AuthTokens loginWithGoogle(String googleSub, String email, String platform, String deviceName, String locale) {
        Optional<User> existing = userRepository.findByGoogleSubAndDeletedAtIsNull(googleSub);
        boolean isNew = existing.isEmpty();
        User user = existing.orElseGet(() -> createUser(null, email, User.AuthProvider.GOOGLE, googleSub, locale));
        ensureNotBlocked(user);

        UserDevice device = registerOrTouchDevice(user.getId(), platform, deviceName, null, null);
        return issueTokenPair(user, device.getId(), null, isNew);
    }

    @Transactional
    public AuthTokens createGuestSession(String platform, String deviceName, String locale) {
        User user = createUser(null, null, User.AuthProvider.GUEST, null, locale);
        UserDevice device = registerOrTouchDevice(user.getId(), platform, deviceName, null, null);
        return issueTokenPair(user, device.getId(), null, true);
    }

    /**
     * Rotates refresh token; if an already-revoked token is replayed, revokes the entire token family (TZ 15.1).
     */
    @Transactional
    public AuthTokens refresh(String rawRefreshToken) {
        String hash = jwtTokenService.hashToken(rawRefreshToken);
        RefreshToken token = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED, "Refresh token topilmadi"));

        Instant now = Instant.now();
        if (token.isRevoked()) {
            refreshTokenRepository.revokeFamily(token.getFamilyId(), now);
            throw new ApiException(ErrorCode.TOKEN_REUSE_DETECTED, "Refresh token qayta ishlatildi, sessiya bekor qilindi");
        }
        if (token.isExpired()) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "Refresh token muddati tugagan");
        }

        User user = userRepository.findById(token.getUserId())
                .filter(u -> u.getDeletedAt() == null)
                .orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED, "Foydalanuvchi topilmadi"));
        ensureNotBlocked(user);

        token.setRevokedAt(now);
        refreshTokenRepository.save(token);

        return issueTokenPair(user, token.getDeviceId(), token.getFamilyId(), false);
    }

    @Transactional
    public void logout(UUID userId, String rawRefreshToken) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            String hash = jwtTokenService.hashToken(rawRefreshToken);
            refreshTokenRepository.findByTokenHash(hash)
                    .filter(t -> t.getUserId().equals(userId))
                    .ifPresent(t -> refreshTokenRepository.revokeFamily(t.getFamilyId(), Instant.now()));
        } else {
            refreshTokenRepository.revokeAllForUser(userId, Instant.now());
        }
    }

    @Transactional
    public UserDevice registerDevice(UUID userId, String platform, String deviceName, String fcmToken, String appVersion) {
        // A push token belongs to one app install. If it was registered before (same phone, other
        // account, or an earlier launch), keep one row for this user and take it from everyone else,
        // so nobody receives another account's notifications.
        UserDevice own = null;
        for (UserDevice d : deviceRepository.findAllByFcmToken(fcmToken)) {
            if (own == null && d.getUserId().equals(userId) && d.getDeletedAt() == null) {
                own = d;
            } else {
                d.setFcmToken(null);
            }
        }
        if (own != null) {
            if (deviceName != null) own.setDeviceName(deviceName);
            if (appVersion != null) own.setAppVersion(appVersion);
            own.setLastSeenAt(Instant.now());
            return own;
        }
        return registerOrTouchDevice(userId, platform, deviceName, fcmToken, appVersion);
    }

    @Transactional
    public void requestAccountDeletion(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Foydalanuvchi topilmadi"));
        user.setStatus(User.Status.DELETED);
        user.setDeletionRequestedAt(Instant.now());
        user.softDelete();
        userRepository.save(user);
        refreshTokenRepository.revokeAllForUser(userId, Instant.now());
    }

    @Override
    public Optional<UserMeta> findUserMeta(UUID userId) {
        return userRepository.findById(userId)
                .filter(u -> u.getDeletedAt() == null)
                .map(this::toMeta);
    }

    @Override
    public List<UserMeta> searchUsers(String query, String status, String plan, int page, int size) {
        User.Status st = (status == null || status.isBlank()) ? null : User.Status.valueOf(status.toUpperCase());
        User.Plan pl = (plan == null || plan.isBlank()) ? null : User.Plan.valueOf(plan.toUpperCase());
        String q = (query == null || query.isBlank()) ? null : query.trim();
        return userRepository.search(q, st, pl, PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size))))
                .stream()
                .map(this::toMeta)
                .toList();
    }

    @Override
    public long countActiveUsers() {
        return userRepository.countByStatusAndDeletedAtIsNull(User.Status.ACTIVE);
    }

    @Override
    @Transactional
    public void updateStatus(UUID userId, String status) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Foydalanuvchi topilmadi"));
        User.Status next = User.Status.valueOf(status.toUpperCase());
        user.setStatus(next);
        userRepository.save(user);
        if (next != User.Status.ACTIVE) {
            refreshTokenRepository.revokeAllForUser(userId, Instant.now());
        }
    }

    @Override
    @Transactional
    public void updatePlan(UUID userId, String plan) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Foydalanuvchi topilmadi"));
        user.setPlan(User.Plan.valueOf(plan.toUpperCase()));
        userRepository.save(user);
    }

    @Override
    @Transactional
    public void revokeAllSessions(UUID userId) {
        refreshTokenRepository.revokeAllForUser(userId, Instant.now());
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> pushTokens(UUID userId) {
        return deviceRepository.findAllByUserIdAndDeletedAtIsNull(userId).stream()
                .map(UserDevice::getFcmToken)
                .filter(t -> t != null && !t.isBlank())
                .distinct()
                .toList();
    }

    @Override
    @Transactional
    public void forgetPushToken(String token) {
        deviceRepository.findAllByFcmToken(token).forEach(d -> d.setFcmToken(null));
    }

    private User createUser(String phone, String email, User.AuthProvider provider, String googleSub, String locale) {
        User user = new User();
        user.setPhone(phone);
        user.setEmail(email);
        user.setAuthProvider(provider);
        user.setGoogleSub(googleSub);
        user.setStatus(User.Status.ACTIVE);
        user.setPlan(User.Plan.FREE);
        User saved = userRepository.save(user);
        eventPublisher.publishEvent(new UserCreatedEvent(saved.getId(), locale != null ? locale : "uz-Latn"));
        return saved;
    }

    private UserDevice registerOrTouchDevice(UUID userId, String platform, String deviceName, String fcmToken, String appVersion) {
        UserDevice device = new UserDevice();
        device.setUserId(userId);
        device.setPlatform(platform != null ? platform.toUpperCase() : "ANDROID");
        device.setDeviceName(deviceName);
        device.setFcmToken(fcmToken);
        device.setAppVersion(appVersion);
        device.setLastSeenAt(Instant.now());
        return deviceRepository.save(device);
    }

    private AuthTokens issueTokenPair(User user, UUID deviceId, UUID existingFamilyId, boolean isNew) {
        String access = jwtTokenService.issueAccessToken(user);
        String rawRefresh = jwtTokenService.generateOpaqueRefreshToken();
        RefreshToken rt = new RefreshToken();
        rt.setUserId(user.getId());
        rt.setDeviceId(deviceId);
        rt.setTokenHash(jwtTokenService.hashToken(rawRefresh));
        rt.setFamilyId(existingFamilyId != null ? existingFamilyId : UuidV7.generate());
        rt.setExpiresAt(Instant.now().plus(jwtTokenService.refreshTtlDays(), ChronoUnit.DAYS));
        refreshTokenRepository.save(rt);

        return new AuthTokens(
                access,
                rawRefresh,
                jwtTokenService.accessTtlSeconds(),
                user.getId(),
                isNew,
                user.getPlan().name()
        );
    }

    private void ensureNotBlocked(User user) {
        if (user.getStatus() == User.Status.BLOCKED) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Akkaunt bloklangan");
        }
        if (user.getStatus() == User.Status.DELETED) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "Akkaunt oʻchirilgan");
        }
    }

    private String normalizePhone(String raw) {
        String digits = raw.replaceAll("[^\\d+]", "");
        if (!digits.startsWith("+")) {
            digits = "+" + digits;
        }
        return digits;
    }

    private UserMeta toMeta(User u) {
        return new UserMeta(
                u.getId(),
                maskPhone(u.getPhone()),
                u.getEmail(),
                u.getStatus().name(),
                u.getPlan().name(),
                u.getCreatedAt()
        );
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 6) {
            return phone;
        }
        return phone.substring(0, 6) + "*****" + phone.substring(phone.length() - 2);
    }
}
