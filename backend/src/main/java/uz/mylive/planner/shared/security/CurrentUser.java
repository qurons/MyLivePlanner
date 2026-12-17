package uz.mylive.planner.shared.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;

import java.util.UUID;

/**
 * Extracts authenticated user identity strictly from verified JWT claims.
 */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static UUID requireUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "Foydalanuvchi aniqlanmadi");
        }
        return UUID.fromString(jwt.getSubject());
    }

    public static UUID id(Jwt jwt) {
        if (jwt == null) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "Foydalanuvchi aniqlanmadi");
        }
        return UUID.fromString(jwt.getSubject());
    }

    public static String plan(Jwt jwt) {
        if (jwt == null) {
            return "FREE";
        }
        String claim = jwt.getClaimAsString("plan");
        return claim != null ? claim : "FREE";
    }

    public static boolean isPremium(Jwt jwt) {
        return "PREMIUM".equalsIgnoreCase(plan(jwt));
    }
}
