package uz.mylive.planner.planning.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import uz.mylive.planner.shared.domain.BaseEntity;

import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "habits")
public class Habit extends BaseEntity {

    public enum Kind { BUILD, BREAK }
    public enum FrequencyType { DAILY, WEEKLY_N, SPECIFIC_DAYS }

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "goal_id")
    private UUID goalId;

    @Column(name = "role_id")
    private UUID roleId;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 16)
    private Kind kind = Kind.BUILD;

    @Column(name = "identity_statement", length = 255)
    private String identityStatement;

    @Column(name = "cue_time")
    private LocalTime cueTime;

    @Column(name = "cue_place", length = 128)
    private String cuePlace;

    @Column(name = "stack_after_habit_id")
    private UUID stackAfterHabitId;

    @Column(name = "minimal_version", length = 255)
    private String minimalVersion;

    @Column(name = "bundle_with", length = 255)
    private String bundleWith;

    @Column(name = "reward", length = 255)
    private String reward;

    @Enumerated(EnumType.STRING)
    @Column(name = "frequency_type", nullable = false, length = 24)
    private FrequencyType frequencyType = FrequencyType.DAILY;

    @Column(name = "days_mask", nullable = false)
    private int daysMask = 127;

    @Column(name = "times_per_week")
    private Integer timesPerWeek;

    @Column(name = "target_count", nullable = false)
    private int targetCount = 1;

    @Column(name = "unit", length = 32)
    private String unit;

    @Column(name = "reminder_time")
    private LocalTime reminderTime;

    @Column(name = "streak_current", nullable = false)
    private int streakCurrent = 0;

    @Column(name = "streak_best", nullable = false)
    private int streakBest = 0;

    @Column(name = "clean_days", nullable = false)
    private int cleanDays = 0;

    @Column(name = "archived", nullable = false)
    private boolean archived = false;

    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public UUID getGoalId() { return goalId; }
    public void setGoalId(UUID goalId) { this.goalId = goalId; }
    public UUID getRoleId() { return roleId; }
    public void setRoleId(UUID roleId) { this.roleId = roleId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public Kind getKind() { return kind; }
    public void setKind(Kind kind) { this.kind = kind; }
    public String getIdentityStatement() { return identityStatement; }
    public void setIdentityStatement(String identityStatement) { this.identityStatement = identityStatement; }
    public LocalTime getCueTime() { return cueTime; }
    public void setCueTime(LocalTime cueTime) { this.cueTime = cueTime; }
    public String getCuePlace() { return cuePlace; }
    public void setCuePlace(String cuePlace) { this.cuePlace = cuePlace; }
    public UUID getStackAfterHabitId() { return stackAfterHabitId; }
    public void setStackAfterHabitId(UUID stackAfterHabitId) { this.stackAfterHabitId = stackAfterHabitId; }
    public String getMinimalVersion() { return minimalVersion; }
    public void setMinimalVersion(String minimalVersion) { this.minimalVersion = minimalVersion; }
    public String getBundleWith() { return bundleWith; }
    public void setBundleWith(String bundleWith) { this.bundleWith = bundleWith; }
    public String getReward() { return reward; }
    public void setReward(String reward) { this.reward = reward; }
    public FrequencyType getFrequencyType() { return frequencyType; }
    public void setFrequencyType(FrequencyType frequencyType) { this.frequencyType = frequencyType; }
    public int getDaysMask() { return daysMask; }
    public void setDaysMask(int daysMask) { this.daysMask = daysMask; }
    public Integer getTimesPerWeek() { return timesPerWeek; }
    public void setTimesPerWeek(Integer timesPerWeek) { this.timesPerWeek = timesPerWeek; }
    public int getTargetCount() { return targetCount; }
    public void setTargetCount(int targetCount) { this.targetCount = targetCount; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public LocalTime getReminderTime() { return reminderTime; }
    public void setReminderTime(LocalTime reminderTime) { this.reminderTime = reminderTime; }
    public int getStreakCurrent() { return streakCurrent; }
    public void setStreakCurrent(int streakCurrent) { this.streakCurrent = streakCurrent; }
    public int getStreakBest() { return streakBest; }
    public void setStreakBest(int streakBest) { this.streakBest = streakBest; }
    public int getCleanDays() { return cleanDays; }
    public void setCleanDays(int cleanDays) { this.cleanDays = cleanDays; }
    public boolean isArchived() { return archived; }
    public void setArchived(boolean archived) { this.archived = archived; }
}
