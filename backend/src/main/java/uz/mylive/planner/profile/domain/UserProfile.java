package uz.mylive.planner.profile.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import uz.mylive.planner.shared.domain.BaseEntity;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_profiles")
public class UserProfile extends BaseEntity {

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Column(name = "name", length = 120)
    private String name;

    @Column(name = "birth_year")
    private Integer birthYear;

    @Column(name = "locale", nullable = false, length = 16)
    private String locale = "uz-Latn";

    @Column(name = "timezone", nullable = false, length = 64)
    private String timezone = "Asia/Tashkent";

    @Column(name = "base_currency", nullable = false, length = 3)
    private String baseCurrency = "UZS";

    @Column(name = "week_start", nullable = false, length = 16)
    private String weekStart = "MONDAY";

    @Column(name = "coach_style", nullable = false, length = 24)
    private String coachStyle = "GENTLE";

    @Column(name = "ai_finance_consent", nullable = false)
    private boolean aiFinanceConsent = false;

    @Column(name = "ai_consent_given_at")
    private Instant aiConsentGivenAt;

    @Column(name = "onboarding_done", nullable = false)
    private boolean onboardingDone = false;

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getBirthYear() { return birthYear; }
    public void setBirthYear(Integer birthYear) { this.birthYear = birthYear; }
    public String getLocale() { return locale; }
    public void setLocale(String locale) { this.locale = locale; }
    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }
    public String getBaseCurrency() { return baseCurrency; }
    public void setBaseCurrency(String baseCurrency) { this.baseCurrency = baseCurrency; }
    public String getWeekStart() { return weekStart; }
    public void setWeekStart(String weekStart) { this.weekStart = weekStart; }
    public String getCoachStyle() { return coachStyle; }
    public void setCoachStyle(String coachStyle) { this.coachStyle = coachStyle; }
    public boolean isAiFinanceConsent() { return aiFinanceConsent; }
    public void setAiFinanceConsent(boolean aiFinanceConsent) { this.aiFinanceConsent = aiFinanceConsent; }
    public Instant getAiConsentGivenAt() { return aiConsentGivenAt; }
    public void setAiConsentGivenAt(Instant aiConsentGivenAt) { this.aiConsentGivenAt = aiConsentGivenAt; }
    public boolean isOnboardingDone() { return onboardingDone; }
    public void setOnboardingDone(boolean onboardingDone) { this.onboardingDone = onboardingDone; }
}
