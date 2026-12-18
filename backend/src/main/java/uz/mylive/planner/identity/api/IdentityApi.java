package uz.mylive.planner.identity.api;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IdentityApi {

    record UserMeta(
            UUID id,
            String maskedPhone,
            String email,
            String status,
            String plan,
            Instant createdAt
    ) {
    }

    Optional<UserMeta> findUserMeta(UUID userId);

    List<UserMeta> searchUsers(String query, String status, String plan, int page, int size);

    long countActiveUsers();

    void updateStatus(UUID userId, String status);

    void updatePlan(UUID userId, String plan);

    void revokeAllSessions(UUID userId);

    /** FCM registration tokens of the user's active devices. */
    List<String> pushTokens(UUID userId);

    /** Forgets a token that FCM reported as no longer registered. */
    void forgetPushToken(String token);
}
