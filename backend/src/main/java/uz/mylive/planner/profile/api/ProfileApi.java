package uz.mylive.planner.profile.api;

import java.util.List;
import java.util.UUID;

public interface ProfileApi {

    record ProfileSummary(
            UUID userId,
            String name,
            String locale,
            String timezone,
            String baseCurrency,
            String coachStyle,
            boolean aiFinanceConsent,
            List<String> lifeAreaNames,
            List<String> roleNames,
            String missionStatement
    ) {
    }

    ProfileSummary getSummary(UUID userId);

    String getBaseCurrency(UUID userId);

    /** "uz-Latn", "ru" or "en". */
    String getLocale(UUID userId);

    boolean hasAiFinanceConsent(UUID userId);

    /** True when the role exists, is not deleted and belongs to the user. */
    boolean ownsRole(UUID userId, UUID roleId);

    /** True when the life area exists, is not deleted and belongs to the user. */
    boolean ownsLifeArea(UUID userId, UUID areaId);
}
