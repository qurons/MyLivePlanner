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

    boolean hasAiFinanceConsent(UUID userId);
}
