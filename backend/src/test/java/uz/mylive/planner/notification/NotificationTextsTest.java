package uz.mylive.planner.notification;

import org.junit.jupiter.api.Test;
import uz.mylive.planner.notification.application.NotificationTexts;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationTextsTest {

    private final Map<String, Object> payload = Map.of("spent", "920000.00", "limitAmount", "1100000");

    @Test
    void budgetAlertsFollowTheUserLanguage() {
        assertThat(NotificationTexts.render("BUDGET_THRESHOLD_80", payload, "uz-Latn").orElseThrow().body())
                .isEqualTo("Bu oy 920 000 / 1 100 000 sarflandi.");
        assertThat(NotificationTexts.render("BUDGET_THRESHOLD_100", payload, "ru").orElseThrow().title())
                .isEqualTo("Бюджет исчерпан");
        assertThat(NotificationTexts.render("BUDGET_THRESHOLD_80", payload, "en").orElseThrow().title())
                .isEqualTo("80% of a budget used");
        assertThat(NotificationTexts.render("BUDGET_THRESHOLD_80", payload, null)).isPresent();
    }

    @Test
    void unknownTypesAreNotRendered() {
        assertThat(NotificationTexts.render("SOMETHING_NEW", payload, "en")).isEmpty();
    }
}
